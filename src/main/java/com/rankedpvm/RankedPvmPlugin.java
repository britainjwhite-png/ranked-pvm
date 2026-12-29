package com.rankedpvm;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ScheduledExecutorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.HitsplatID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.Text;

/**
 * Month 1 logger: records the local player's own stats in each Fractured Archive room and saves them to a file
 * in .runelite/plugin-data/ranked-pvm/tfa. Nothing is sent anywhere, and nothing is shown during a fight.
 */
@Slf4j
@PluginDescriptor(
	name = "Ranked PvM",
	description = "Records your own stats for each room of The Fractured Archive",
	tags = {"tfa", "raid", "stats", "rank"},
	internalName = "ranked-pvm"
)
public class RankedPvmPlugin extends Plugin
{
	private static final Pattern COMPLETE = Pattern.compile(
		"Challenge complete: (.+?)\\. Duration: (\\d+:\\d+(?:\\.\\d+)?)(?:.*?Total: (\\d+:\\d+(?:\\.\\d+)?))?");

	@Inject
	private Client client;

	@Inject
	private RankedPvmConfig config;

	@Inject
	private Gson gson;

	@Inject
	private ScheduledExecutorService executor;

	private RoomRecord current;
	/** Region of a room that just ended, so we don't start a new record until the player leaves it */
	private int finishedRegion = -1;
	private int lastSpecEnergy = -1;

	@Override
	protected void startUp()
	{
		log.debug("Ranked PvM started");
	}

	@Override
	protected void shutDown()
	{
		finish(false);
		finishedRegion = -1;
		lastSpecEnergy = -1;
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		Player me = client.getLocalPlayer();
		if (me == null)
		{
			return;
		}
		LocalPoint local = me.getLocalLocation();
		if (local == null)
		{
			return;
		}
		WorldPoint world = WorldPoint.fromLocalInstance(client, local);
		int region = world == null ? -1 : world.getRegionID();
		String room = TfaRooms.BY_REGION.get(region);
		int t = client.getTickCount();

		if (current != null && current.region != region)
		{
			// left the room without a "Challenge complete" line: a wipe or a teleport out
			finish(false);
		}
		if (region != finishedRegion)
		{
			finishedRegion = -1;
		}
		if (current == null && room != null && finishedRegion == -1)
		{
			start(room, region, t);
		}
		if (current != null)
		{
			current.lastTick = t;
			current.status.add(new int[]{
				t,
				client.getBoostedSkillLevel(Skill.HITPOINTS),
				client.getBoostedSkillLevel(Skill.PRAYER),
				client.getVarpValue(VarPlayerID.SA_ENERGY)});
		}
	}

	private void start(String room, int region, int tick)
	{
		current = new RoomRecord();
		current.room = room;
		Player me = client.getLocalPlayer();
		current.rsn = me == null ? null : me.getName();
		current.region = region;
		current.firstTick = tick;
		current.lastTick = tick;
		current.startedAtMillis = System.currentTimeMillis();
		lastSpecEnergy = client.getVarpValue(VarPlayerID.SA_ENERGY);
		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		if (worn != null)
		{
			recordGear(worn, tick);
		}
		log.debug("Room started: {}", room);
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		if (current == null)
		{
			return;
		}
		Actor target = event.getActor();
		int amount = event.getHitsplat().getAmount();
		int t = client.getTickCount();
		if (target == client.getLocalPlayer())
		{
			int type = event.getHitsplat().getHitsplatType();
			// everything that costs HP counts (damage, block, poison, bleed, burn...), heals don't
			if (type != HitsplatID.HEAL)
			{
				current.damageTaken += amount;
			}
			current.hitsTaken.add(new int[]{t, amount, type});
		}
		else if (target instanceof NPC && event.getHitsplat().isMine())
		{
			current.damageDealt += amount;
			current.hitsDealt++;
			current.hits.add(new int[]{t, ((NPC) target).getId(), amount});
		}
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		if (current != null && event.getActor() == client.getLocalPlayer())
		{
			current.animations.add(new int[]{client.getTickCount(), event.getActor().getAnimation()});
		}
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		if (event.getVarpId() != VarPlayerID.SA_ENERGY)
		{
			return;
		}
		int now = event.getValue();
		if (current != null && lastSpecEnergy >= 0 && now < lastSpecEnergy)
		{
			current.specs.add(new int[]{client.getTickCount(), lastSpecEnergy, now});
		}
		lastSpecEnergy = now;
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (current != null && event.getContainerId() == InventoryID.WORN)
		{
			recordGear(event.getItemContainer(), client.getTickCount());
		}
	}

	private void recordGear(ItemContainer worn, int tick)
	{
		Item[] items = worn.getItems();
		int[] row = new int[15];
		row[0] = tick;
		for (int i = 0; i < 14; i++)
		{
			row[i + 1] = i < items.length ? items[i].getId() : -1;
		}
		current.gear.add(row);
	}

	@Subscribe
	public void onActorDeath(ActorDeath event)
	{
		if (current != null && event.getActor() == client.getLocalPlayer())
		{
			current.deaths++;
			current.deathTicks.add(client.getTickCount());
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (current == null || event.getType() != ChatMessageType.GAMEMESSAGE)
		{
			return;
		}
		Matcher m = COMPLETE.matcher(Text.removeTags(event.getMessage()));
		if (!m.find())
		{
			return;
		}
		current.officialDuration = m.group(2);
		current.officialTotal = m.group(3);
		finishedRegion = current.region;
		finish(true);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			finish(false);
		}
	}

	private void finish(boolean completed)
	{
		RoomRecord r = current;
		current = null;
		if (r == null)
		{
			return;
		}
		r.completed = completed;
		log.debug("Room ended: {} completed={}", r.room, completed);
		if (!completed && r.hitsDealt == 0)
		{
			// walked through a room's area without fighting (the Guardian room is also the way between rooms)
			return;
		}
		if (completed)
		{
			trimToOfficialTime(r);
		}

		if (completed && config.chatSummary())
		{
			client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", String.format(
				"Ranked PvM: %s, %d damage, %d specs used, %d damage taken, %d deaths",
				r.room, r.damageDealt, r.specs.size(), r.damageTaken, r.deaths), null);
		}
		if (!config.saveRooms())
		{
			return;
		}

		String json = gson.toJson(r);
		String name = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date(r.startedAtMillis))
			+ "_" + r.room.replaceAll("[^A-Za-z]", "") + (completed ? "" : "_incomplete") + ".json";
		// disk writes stay off the client thread
		executor.submit(() ->
		{
			try
			{
				Filepath dir = getPluginDirectory().join("tfa");
				dir.createDirectories();
				dir.join(name).write(json);
			}
			catch (Exception e)
			{
				log.warn("Ranked PvM could not save {}", name, e);
			}
		});
	}

	/**
	 * The room's official time starts before the end by the "Duration" in the Challenge complete line. Hits before that
	 * (walking in, the previous room's leftovers) are dropped, so totals match Combat Logger / runelogs exactly.
	 */
	private static void trimToOfficialTime(RoomRecord r)
	{
		Integer ticks = durationTicks(r.officialDuration);
		if (ticks == null)
		{
			return;
		}
		int start = r.lastTick - ticks;
		r.officialStartTick = start;
		r.hits.removeIf(h -> h[0] < start);
		r.hitsTaken.removeIf(h -> h[0] < start);
		r.damageDealt = 0;
		r.hitsDealt = 0;
		for (int[] h : r.hits)
		{
			r.damageDealt += h[2];
			r.hitsDealt++;
		}
		r.damageTaken = 0;
		for (int[] h : r.hitsTaken)
		{
			if (h[2] != HitsplatID.HEAL)
			{
				r.damageTaken += h[1];
			}
		}
		r.specs.removeIf(sp -> sp[0] < start);
	}

	/** "2:07" or "7:21.60" to game ticks (0.6 s each) */
	private static Integer durationTicks(String d)
	{
		if (d == null)
		{
			return null;
		}
		String[] p = d.split(":");
		if (p.length != 2)
		{
			return null;
		}
		try
		{
			return (int) Math.round((Integer.parseInt(p[0]) * 60 + Double.parseDouble(p[1])) / 0.6);
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	@Provides
	RankedPvmConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(RankedPvmConfig.class);
	}
}
