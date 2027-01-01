package com.rankedpvm;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.inject.Provides;
import java.io.BufferedReader;
import java.nio.file.attribute.FileTime;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.Date;
import java.util.concurrent.ScheduledExecutorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.swing.JOptionPane;
import lombok.Getter;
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
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PartyChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.PartyService;
import net.runelite.client.party.WSClient;
import net.runelite.client.party.events.UserJoin;
import net.runelite.client.party.events.UserPart;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.LinkBrowser;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;
import okhttp3.OkHttpClient;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.Text;

/**
 * Ranked PvM: records the local player's own stats in each Fractured Archive room (saved in
 * .runelite/plugin-data/ranked-pvm). With "Upload rooms for TFA ranks" turned on (off by default), it sends those
 * stats to api.rankedpvm.com and shows the rank that comes back. No fight help of any kind is shown, and nothing about
 * other players is recorded or sent; party rank badges are checked with a key shipped in the plugin.
 */
@Slf4j
@PluginDescriptor(
	name = "Ranked PvM",
	description = "TFA skill ranks. Needs the Combat Logger plugin too (you or a teammate)",
	tags = {"tfa", "raid", "stats", "rank"},
	internalName = "ranked-pvm"
)
public class RankedPvmPlugin extends Plugin
{
	static final Pattern COMPLETE = Pattern.compile(
		"Challenge complete: (.+?)\\. Duration: (\\d+:\\d+(?:\\.\\d+)?)(?:.*?Total: (\\d+:\\d+(?:\\.\\d+)?))?");

	@Inject
	private Client client;

	@Inject
	private RankedPvmConfig config;

	@Inject
	private Gson gson;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private OkHttpClient httpClient;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private PartyService partyService;

	@Inject
	private WSClient wsClient;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private RankedPvmOverlay overlay;

	@Inject
	private ConfigManager configManager;

	@Inject
	private PluginManager pluginManager;

	@Inject
	private ClientThread clientThread;

	private ScheduledFuture<?> refreshTask;
	private final List<ScheduledFuture<?>> checkBacks = new java.util.concurrent.CopyOnWriteArrayList<>();
	private volatile ScheduledFuture<?> updatePoll;
	private static final String RANKS_PAGE = "https://rankedpvm.com/ranks/";
	private static final String SETUP_PAGE = "https://rankedpvm.com/setup/";
	private static final String HELP_PAGE = "https://rankedpvm.com/help/";

	/** Ranks come from raids on runelogs, which the separate Combat Logger plugin sends there. */
	enum Logger
	{
		MISSING, OFF, NOT_LIVE, READY
	}

	private static final long REMIND_EVERY_MS = 60L * 60 * 1000;
	private volatile long remindedAt;
	/** true from uploading an Ocellus kill until the server says whether that raid was ranked */
	private volatile boolean waitingForRank;
	/** the logged-in character, read on the client thread */
	private volatile String myName;
	/** uploads are on but the server doesn't know a character for this PC yet */
	private volatile boolean needsHello;
	private volatile RankCard.Info cardInfo;

	/** raids done and needed before a tier shows, or null once it does */
	@Getter
	private volatile int[] overlayPlacement;

	/** where the last SR change came from, shown under the rank by RankedPvmOverlay */
	static class Breakdown
	{
		final int change;
		final List<String[]> parts;

		Breakdown(int change, List<String[]> parts)
		{
			this.change = change;
			this.parts = parts;
		}
	}

	@Getter
	private volatile Breakdown breakdown;

	void clearBreakdown(Breakdown b)
	{
		if (breakdown == b)
		{
			breakdown = null;
		}
	}

	/** what the overlay shows; set from the server's answer */
	@Getter
	private volatile String overlayTier;
	@Getter
	private volatile Integer overlaySr;
	@Getter
	private volatile Integer overlayToNext;
	@Getter
	private volatile String overlayNextTier;
	/** SR where the current tier starts (from the server's tier ladder), for the progress bar */
	@Getter
	private volatile Integer overlayFloor;
	private volatile int lastRegion = -1;
	private volatile String cardUrl;
	/** this player's own signed rank, shared with the party only if they turned that on */
	private volatile JsonObject myBadge;
	/**
	 * The Ranked PvM server's public key for party rank badges (also served at api.rankedpvm.com/v1/pubkey). Shipped in the
	 * plugin so checking a teammate's badge never contacts the server: players who haven't turned uploading on send nothing.
	 */
	static final String BADGE_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEwRVPRtEX9wrk3KzBGxRNW9hjzH6kIuuOd5hZiKJDwzVHkq8kAjI7Osl/3wQPtogC2n5rN0OJT8510Z1B9VWBEg==";
	private static final PublicKey badgeKey = loadBadgeKey();

	private static PublicKey loadBadgeKey()
	{
		try
		{
			return KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(BADGE_KEY)));
		}
		catch (Exception e)
		{
			return null;
		}
	}
	/** party member id -> "Name: Tier SR", only for ranks that passed the signature check */
	private final Map<Long, String> partyRanks = new ConcurrentHashMap<>();
	private static final long BADGE_MAX_AGE_S = 48 * 3600;

	private ApiClient api;
	private RankedPvmPanel panel;
	private NavigationButton navButton;
	/** this PC's install secret for api.rankedpvm.com; kept in plugin-data, never in config (config syncs to the cloud) */
	private volatile String secret;
	private volatile boolean requestingInstall;
	/** set by "Delete my data", so the panel confirms it instead of the usual uploads-off text */
	private volatile boolean justDeleted;
	private static final long PENDING_MAX_AGE_MS = 7L * 24 * 3600 * 1000;

	private RoomRecord current;
	/** Region of a room that just ended, so we don't start a new record until the player leaves it */
	private int finishedRegion = -1;
	private int lastSpecEnergy = -1;

	@Override
	protected void startUp()
	{
		api = new ApiClient(httpClient, gson);
		panel = new RankedPvmPanel();
		panel.refresh.addActionListener(e -> executor.submit(this::refreshState));
		panel.newCode.addActionListener(e -> requestLinkCode());
		panel.openCard.addActionListener(e ->
		{
			String url = cardUrl;
			if (url != null)
			{
				LinkBrowser.browse(url);
			}
		});
		panel.deleteData.addActionListener(e -> confirmDelete());
		panel.help.addActionListener(e -> LinkBrowser.browse(HELP_PAGE));
		panel.copyCard.addActionListener(e -> copyCard());
		panel.setupGuide.addActionListener(e -> LinkBrowser.browse(SETUP_PAGE));
		panel.howRanks.addActionListener(e -> LinkBrowser.browse(RANKS_PAGE));
		wsClient.registerMessage(RankShareMessage.class);
		overlayManager.add(overlay);
		// ranks update hourly on the server: look every 10 minutes so the panel and overlay catch up without a click
		refreshTask = executor.scheduleAtFixedRate(() ->
		{
			if (config.uploadRooms())
			{
				refreshMe();
			}
		}, 10, 10, TimeUnit.MINUTES);
		navButton = NavigationButton.builder()
			.tooltip("Ranked PvM")
			.icon(ImageUtil.loadImageResource(getClass(), "icon.png"))
			.priority(8)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);
		updateSetup();
		updatePartyPanel();
		executor.submit(() ->
		{
			loadInstall();
			refreshState();
			sendPending();
		});
		log.debug("Ranked PvM started");
	}

	@Override
	protected void shutDown()
	{
		api.close();		// first, so a room cut short below is kept on this PC instead of sent
		clientToolbar.removeNavigation(navButton);
		overlayManager.remove(overlay);
		if (refreshTask != null)
		{
			refreshTask.cancel(false);
			refreshTask = null;
		}
		checkBacks.forEach(f -> f.cancel(false));
		checkBacks.clear();
		stopUpdatePoll();
		wsClient.unregisterMessage(RankShareMessage.class);
		partyRanks.clear();
		finish(false);
		finishedRegion = -1;
		lastSpecEnergy = -1;
		lastRegion = -1;
		remindedAt = 0;
		waitingForRank = false;
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		Player me = client.getLocalPlayer();
		if (me == null)
		{
			return;
		}
		if (me.getName() != null && !me.getName().equals(myName))
		{
			boolean switched = myName != null;
			myName = me.getName();
			if (switched)
			{
				clearOverlay();		// never show one character's rank on another
				executor.submit(this::refreshMe);
			}
		}
		if (needsHello && myName != null)
		{
			sayHello();
		}
		LocalPoint local = me.getLocalLocation();
		if (local == null)
		{
			return;
		}
		WorldPoint world = WorldPoint.fromLocalInstance(client, local);
		int region = world == null ? -1 : world.getRegionID();
		String room = TfaRooms.BY_REGION.get(region);
		boolean wasInRaid = isInRaid();
		lastRegion = region;
		if (!wasInRaid && isInRaid())
		{
			remindAboutLogger();
		}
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
		if (completed)
		{
			panel.showLastRoom(String.format("%s %s<br>%,d damage, %d specs used<br>%d damage taken, %d deaths",
				r.room, r.officialDuration == null ? "" : r.officialDuration, r.damageDealt, r.specs.size(), r.damageTaken, r.deaths));
		}

		String json = gson.toJson(r);
		String pendingName = r.startedAtMillis + "_" + r.room.replaceAll("[^A-Za-z]", "") + ".json";
		if (config.uploadRooms())
		{
			upload(pendingName, json);
			if (completed && "Ocellus".equals(r.room))
			{
				waitingForRank = true;
			}
		}
		if (!config.saveRooms())
		{
			return;
		}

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

	// ---- uploads and the side panel ----

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (RankedPvmConfig.GROUP.equals(event.getGroup()) && "uploadRooms".equals(event.getKey()))
		{
			updateSetup();
			executor.submit(this::refreshState);
		}
		if (LOGGER_GROUP.equals(event.getGroup()) && LOGGER_LIVE.equals(event.getKey()))
		{
			updateSetup();
		}
		if (RankedPvmConfig.GROUP.equals(event.getGroup()) && "shareRank".equals(event.getKey()))
		{
			shareMyRank();
		}
	}

	// ---- setup: ranks need the separate Combat Logger plugin ----

	private static final String LOGGER_NAME = "Combat Logger";
	private static final String LOGGER_GROUP = "combatlogger";
	private static final String LOGGER_LIVE = "allowLiveLogging";

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		if (LOGGER_NAME.equals(event.getPlugin().getName()))
		{
			updateSetup();
		}
	}

	/** Only looks at whether Combat Logger is on and its "Allow Live Logging" switch; never at its access key. */
	private Logger logger()
	{
		for (Plugin p : pluginManager.getPlugins())
		{
			if (LOGGER_NAME.equals(p.getName()))
			{
				return !pluginManager.isPluginActive(p) ? Logger.OFF
					: "true".equals(configManager.getConfiguration(LOGGER_GROUP, LOGGER_LIVE)) ? Logger.READY : Logger.NOT_LIVE;
			}
		}
		return Logger.MISSING;
	}

	private void updateSetup()
	{
		panel.showSetup(logger(), config.uploadRooms());
	}

	/** Walking into the raid with uploads on but no working Combat Logger: say so while it can still be fixed. */
	private void remindAboutLogger()
	{
		long now = System.currentTimeMillis();
		if (!config.uploadRooms() || now - remindedAt < REMIND_EVERY_MS || logger() == Logger.READY)
		{
			return;
		}
		remindedAt = now;
		chat("Combat Logger isn't set up, so this raid only ranks if a teammate logs it. See the Ranked PvM side panel.");
	}

	private void chat(String text)
	{
		clientThread.invoke(() -> client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", "Ranked PvM: " + text, null));
	}

	/** True inside The Fractured Archive (its rooms and the way between them), for "Show overlay in the raid". */
	boolean isInRaid()
	{
		int r = lastRegion;
		return TfaRooms.BY_REGION.containsKey(r) || r == 16470 || r == 16474;
	}

	// ---- party ranks: each player shares only their own signed rank, and only if they turned it on ----

	private void shareMyRank()
	{
		JsonObject b = myBadge;
		if (!config.shareRank() || b == null || !partyService.isInParty())
		{
			return;
		}
		partyService.send(new RankShareMessage(b.get("payload").getAsString(), b.get("sig").getAsString()));
	}

	@Subscribe
	public void onUserJoin(UserJoin event)
	{
		// a new member hasn't seen our rank yet
		shareMyRank();
		updatePartyPanel();
	}

	@Subscribe
	public void onUserPart(UserPart event)
	{
		partyRanks.remove(event.getMemberId());
		updatePartyPanel();
	}

	@Subscribe
	public void onPartyChanged(PartyChanged event)
	{
		partyRanks.clear();
		updatePartyPanel();
	}

	@Subscribe
	public void onRankShareMessage(RankShareMessage m)
	{
		PartyMember local = partyService.getLocalMember();
		if (local != null && local.getMemberId() == m.getMemberId())
		{
			return;
		}
		if (badgeKey == null)
		{
			return;
		}
		checkShared(m);
	}

	/** Shows a teammate's rank only if the server's signature matches, it is recent, and it is for that member's name. */
	private void checkShared(RankShareMessage m)
	{
		try
		{
			JsonObject o = verifiedBadge(badgeKey, m.getPayload(), m.getSig(), gson, System.currentTimeMillis() / 1000);
			PartyMember who = partyService.getMemberById(m.getMemberId());
			if (o == null || who == null
				|| !Text.standardize(who.getDisplayName()).equals(Text.standardize(o.get("rsn").getAsString())))
			{
				return;
			}
			partyRanks.put(m.getMemberId(), who.getDisplayName() + ": " + str(o, "tier") + " " + o.get("sr").getAsInt());
			updatePartyPanel();
		}
		catch (Exception e)
		{
			log.debug("Ranked PvM ignored a party rank it could not check", e);
		}
	}

	/**
	 * The badge's contents if the server's signature matches and it is no older than 48 hours, otherwise null.
	 * Kept separate from the party code so it can be unit tested.
	 */
	static JsonObject verifiedBadge(PublicKey key, String payloadB64, String sigB64, Gson gson, long nowSeconds) throws Exception
	{
		byte[] payload = Base64.getDecoder().decode(payloadB64);
		Signature v = Signature.getInstance("SHA256withECDSA");
		v.initVerify(key);
		v.update(payload);
		if (!v.verify(Base64.getDecoder().decode(sigB64)))
		{
			return null;
		}
		JsonObject o = gson.fromJson(new String(payload, StandardCharsets.UTF_8), JsonObject.class);
		long age = nowSeconds - o.get("iat").getAsLong();
		return age > BADGE_MAX_AGE_S ? null : o;
	}

	private void updatePartyPanel()
	{
		panel.showParty(new ArrayList<>(partyRanks.values()), partyService.isInParty());
	}

	private void loadInstall()
	{
		try
		{
			Filepath f = getPluginDirectory().join("install.json");
			if (f.exists())
			{
				try (BufferedReader in = f.openBufferedReader())
				{
					JsonObject o = gson.fromJson(in, JsonObject.class);
					secret = o != null && o.has("secret") ? o.get("secret").getAsString() : null;
				}
			}
		}
		catch (Exception e)
		{
			log.warn("Ranked PvM could not read its install file", e);
		}
	}

	private void saveInstall(JsonObject install)
	{
		JsonObject keep = new JsonObject();
		keep.add("install_id", install.get("install_id"));
		keep.add("secret", install.get("secret"));
		try
		{
			Filepath dir = getPluginDirectory();
			dir.createDirectories();
			dir.join("install.json").write(gson.toJson(keep));
		}
		catch (Exception e)
		{
			log.warn("Ranked PvM could not save its install file", e);
		}
	}

	/** Runs off the client thread. Brings the panel up to date with the server. */
	private void refreshState()
	{
		if (!config.uploadRooms())
		{
			forgetRank();
			if (justDeleted)
			{
				panel.showStatus("Your data was deleted from the server and uploads are off.");
			}
			return;
		}
		justDeleted = false;
		if (secret == null)
		{
			if (requestingInstall)
			{
				return;
			}
			requestingInstall = true;
			panel.showStatus("Connecting to the Ranked PvM server...");
			api.newInstall(res ->
			{
				requestingInstall = false;
				if (res == null || !res.has("secret"))
				{
					panel.showStatus("Can't reach the Ranked PvM server right now. Your rooms are kept on this PC and sent later.");
					return;
				}
				secret = res.get("secret").getAsString();
				executor.submit(() -> saveInstall(res));
				refreshMe();
			});
			return;
		}
		refreshMe();
	}

	/** No rank on screen, on the card or for the party. */
	private void clearOverlay()
	{
		overlayTier = null;
		overlaySr = null;
		overlayPlacement = null;
		overlayToNext = null;
		overlayNextTier = null;
		overlayFloor = null;
		breakdown = null;
		cardInfo = null;
		myBadge = null;
	}

	/** OSRS names treat space, hyphen and underscore alike. */
	static boolean sameName(String a, String b)
	{
		return Text.toJagexName(a).equalsIgnoreCase(Text.toJagexName(b));
	}

	/** "Damage -9, Specs +2": what moved SR with the last raid, biggest first; null if nothing did. */
	static String whyLine(JsonElement why)
	{
		List<String[]> parts = whyParts(why);
		return parts.isEmpty() ? null : parts.stream().map(p -> p[0] + " " + p[1]).collect(Collectors.joining(", "));
	}

	/** "Logged 14 of 22 raids since 2 Dec", from the server's count of kills against logs; null if it has none. */
	static String coverageLine(JsonElement c)
	{
		if (c == null || !c.isJsonObject() || num(c.getAsJsonObject(), "logged") == null || num(c.getAsJsonObject(), "kc_gained") == null)
		{
			return null;
		}
		int kills = num(c.getAsJsonObject(), "kc_gained");
		return "Logged " + Math.min(num(c.getAsJsonObject(), "logged"), kills) + " of your last " + kills + " raids";
	}

	/** Uploads are off: show nothing from the server any more, in the panel, on screen or to the party. */
	private void forgetRank()
	{
		stopUpdatePoll();
		overlayTier = null;
		overlaySr = null;
		overlayPlacement = null;
		cardInfo = null;
		needsHello = false;
		overlayToNext = null;
		overlayNextTier = null;
		overlayFloor = null;
		breakdown = null;
		cardUrl = null;
		myBadge = null;
		panel.showUploadsOff(secret != null);
	}

	private void forgetInstall(boolean andRooms)
	{
		secret = null;
		forgetRank();
		executor.submit(() ->
		{
			try
			{
				getPluginDirectory().join("install.json").deleteIfExists();
				Filepath dir = getPluginDirectory().join("pending");
				if (andRooms && dir.exists())
				{
					try (Stream<Filepath> st = dir.walk(1))
					{
						for (Filepath f : st.filter(Filepath::isFile).collect(Collectors.toList()))
						{
							f.deleteIfExists();
						}
					}
				}
			}
			catch (Exception e)
			{
				log.warn("Ranked PvM could not remove its install file", e);
			}
		});
	}

	/** "Delete my data": asks first, then deletes everything this install sent and turns uploads off. */
	private void confirmDelete()
	{
		String s = secret;
		if (s == null)
		{
			return;
		}
		int answer = JOptionPane.showConfirmDialog(panel,
			"Delete every room this PC has sent to the Ranked PvM server, and its Discord link?\n"
				+ "This can't be undone. Uploads will be turned off. Files on this PC are kept.",
			"Delete my data", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
		if (answer != JOptionPane.YES_OPTION)
		{
			return;
		}
		api.deleteMe(s, res ->
		{
			// 401: the server doesn't know this PC any more, so there is nothing left to delete
			if (res == null || res.has("refused") && res.get("refused").getAsInt() != 401)
			{
				panel.showStatus("The server didn't confirm, so your data may still be there. Try again in a few minutes.");
				return;
			}
			justDeleted = true;
			forgetInstall(true);
			configManager.setConfiguration(RankedPvmConfig.GROUP, "uploadRooms", false);	
			executor.submit(this::refreshState);		// confirms it in the panel, also when uploads were off already
		});
	}

	private void refreshMe()
	{
		String s = secret;
		if (s == null || !config.uploadRooms())
		{
			return;
		}
		api.me(s, res ->
		{
			if (!config.uploadRooms())
			{
				return;		// turned off while the answer was on its way
			}
			if (res != null && res.has("refused") && res.get("refused").getAsInt() == 401)
			{
				// the server doesn't know this install: its data was deleted, or the server was restored from a backup. Rooms not sent yet stay here.
				forgetInstall(false);
				panel.showStatus("The server doesn't know this PC any more. Press Refresh to connect again. Rooms not sent yet are kept.");
				return;
			}
			if (res == null || res.has("refused"))
			{
				panel.showStatus("Can't reach the Ranked PvM server right now. Your rooms are kept on this PC and sent later.");
				return;
			}
			int rooms = res.has("rooms") ? res.get("rooms").getAsInt() : 0;
			panel.showDelete(true);
			panel.showStatus("Uploads on. " + rooms + " room" + (rooms == 1 ? "" : "s") + " sent from this PC.");
			// linking is for Taxpayers (report cards); anyone gets their rank, linked or not
			boolean linked = res.has("linked") && res.get("linked").getAsBoolean();
			if (linked)
			{
				panel.showLinked();
			}
			else
			{
				panel.showLinkOffer();
			}
			needsHello = !res.has("rsn") || res.get("rsn").isJsonNull();
			if (res.has("looking_up") && res.get("looking_up").getAsBoolean())
			{
				panel.showStatus("Looking for your past raids on runelogs...");
			}
			else if (res.has("rank_updating") && res.get("rank_updating").getAsBoolean())
			{
				panel.showStatus(updatingText(str(res, "rank_stage")));
			}
			else
			{
				stopUpdatePoll();
			}
			JsonElement lr = res.get("last_raid_ranked");
			boolean unranked = lr != null && !lr.isJsonNull() && !lr.getAsBoolean();
			panel.showUnranked(unranked && needsSetup(str(res, "last_raid_why")));
			if (unranked)
			{
				String reason = whyNot(str(res, "last_raid_why"));
				panel.showStatus(reason);
				if (waitingForRank && !isInRaid())		// already in the next raid: the panel has it
				{
					chat(reason);
				}
			}
			if (lr != null && !lr.isJsonNull())
			{
				waitingForRank = false;
			}
			panel.showNote(str(res, "note"));
			JsonElement rk = res.get("rank");
			if (rk != null && rk.isJsonObject())
			{
				JsonObject o = rk.getAsJsonObject();
				int[] placement = placementOf(o.get("placement"));
				panel.showPlacement(placement, str(o, "predicted_tier"));
				panel.showRecent(recentFrom(o.get("recent"), placement != null));
				panel.showWhy(whyLine(o.get("why")), coverageLine(o.get("log_coverage")));
				panel.showRank(str(o, "tier"), num(o, "sr"), num(o, "sr_change"), str(o, "status"), str(o, "best"), str(o, "work_on"), num(o, "raids"),
					str(o, "next_tier"), num(o, "sr_to_next"));
				Integer sr = num(o, "sr");
				Integer change = num(o, "sr_change");
				Integer toNext = num(o, "sr_to_next");
				overlayTier = sr == null ? null : str(o, "tier");
				overlaySr = sr;
				overlayPlacement = sr == null ? null : placement;
				String name = str(o, "name");
				cardInfo = sr == null || overlayTier == null ? null
					: new RankCard.Info(name == null ? myName : name, overlayTier, sr, change, str(o, "next_tier"), toNext, str(o, "best"), num(o, "raids"));
				panel.showCopy(cardInfo != null);
				overlayToNext = toNext;
				overlayNextTier = str(o, "next_tier");
				if (placement == null)
				{
					noteRaid(str(o, "raid"), change, o.get("why"));
				}
				List<Object[]> ladder = ladderFrom(res.get("ladder"));
				overlayFloor = floorOf(ladder, str(o, "tier"));
				panel.showLadder(ladder, sr == null ? null : str(o, "tier"));
				cardUrl = str(o, "card_url");
				panel.showCardLink(cardUrl != null);
				JsonElement b = res.get("badge");
				myBadge = b != null && b.isJsonObject() ? b.getAsJsonObject() : null;
				if (name != null && myName != null && !sameName(name, myName))
				{
					clearOverlay();		// this is another character of theirs: the panel says whose, the overlay and party don't get it
					panel.showStatus("This is the rank of " + name + ".");
				}
				shareMyRank();
			}
			else
			{
				clearOverlay();
				panel.showCopy(false);
				panel.showPlacement(null, null);
				panel.showRecent(null);
				panel.showRank(null, null, null, null, null, null, null, null, null);
			}
		});
	}

	/** Tells the server which character this is (once), so raids already on runelogs are rated without waiting for the next one. */
	private void sayHello()
	{
		String s = secret;
		String name = myName;
		if (s == null || name == null || !config.uploadRooms())
		{
			return;
		}
		needsHello = false;
		api.hello(s, name, res ->
		{
			if (!api.isClosed() && res != null && res.has("looking_up") && res.get("looking_up").getAsBoolean())
			{
				panel.showStatus("Looking for your past raids on runelogs...");
				stopUpdatePoll();
				updatePoll = executor.scheduleAtFixedRate(this::refreshMe, 30, 30, TimeUnit.SECONDS);
				checkBacks.add(executor.schedule(this::stopUpdatePoll, 15, TimeUnit.MINUTES));
			}
		});
	}

	/** What the rank update is doing right now, as told by the server. */
	static String updatingText(String stage)
	{
		return "rating".equals(stage) ? "Raid found on runelogs. Working out your rank..."
			: "Raid done. Waiting for it to show up on runelogs...";
	}

	/** Only these reasons are fixed by going through the setup steps again. */
	static boolean needsSetup(String why)
	{
		return why == null || "late".equals(why) || "partial".equals(why) || "no_damage".equals(why) || "file".equals(why);
	}

	static String whyNot(String why)
	{
		if ("practice".equals(why))
		{
			return "That was practice mode, so it didn't count. Your rank is unchanged.";
		}
		if ("late".equals(why))
		{
			return "Your last raid wasn't ranked: its log doesn't start at the Archive Guardian.";
		}
		if ("partial".equals(why))
		{
			return "Your last raid wasn't ranked: part of it is missing from the log.";
		}
		if ("solo".equals(why))
		{
			return "Solo raids don't count yet. Your rank is unchanged.";
		}
		if ("no_damage".equals(why))
		{
			return "Your last raid wasn't ranked: your teammate's log couldn't see your damage. Turn on your own Combat Logger, or join their RuneLite party before the raid.";
		}
		if ("no_data".equals(why))
		{
			return "Your last raid wasn't ranked: there aren't enough raids with your team size to compare it with yet.";
		}
		if ("file".equals(why))
		{
			return "Your last raid wasn't ranked: its log was uploaded as a file, and this plugin didn't record the same raid. Turn on live logging in Combat Logger.";
		}
		if ("other_name".equals(why))
		{
			return "Your last raid wasn't ranked: you signed up in Discord under a different name than this character.";
		}
		return "Your last raid wasn't ranked: we couldn't find it on runelogs. Check that Combat Logger has your runelogs key and live logging is on.";
	}

	static int[] placementOf(JsonElement el)
	{
		if (el == null || !el.isJsonObject())
		{
			return null;
		}
		JsonObject o = el.getAsJsonObject();
		return new int[]{o.get("done").getAsInt(), o.get("need").getAsInt()};
	}

	/** Last raids, newest first: {"31 Dec, 1:00 PM", "1723", "+5"}. During placement the numbers stay hidden, like the tier. */
	static List<String[]> recentFrom(JsonElement el, boolean placing)
	{
		if (el == null || !el.isJsonArray() || placing)
		{
			return null;
		}
		List<String[]> out = new ArrayList<>();
		java.time.format.DateTimeFormatter f = java.time.format.DateTimeFormatter.ofPattern("d MMM, h:mm a", java.util.Locale.ENGLISH);
		for (JsonElement row : el.getAsJsonArray())
		{
			JsonObject o = row.getAsJsonObject();
			Integer c = num(o, "change");
			out.add(new String[]{
				java.time.Instant.parse(str(o, "start")).atZone(java.time.ZoneId.systemDefault()).format(f),
				String.valueOf(num(o, "sr")),
				c == null ? "" : (c > 0 ? "+" : "") + c});
		}
		return out;
	}

	/** Puts a picture of your rank on the clipboard, ready to paste into Discord. Nothing is sent anywhere. */
	private void copyCard()
	{
		RankCard.Info info = cardInfo;
		if (info != null)
		{
			panel.showCopied(RankCard.copy(info));
		}
	}

	/** A new raid in the rank since last time: build the SR breakdown for the overlay (not on the very first look). */
	private void noteRaid(String raid, Integer change, JsonElement why)
	{
		if (raid == null)
		{
			return;
		}
		String seen = configManager.getConfiguration(RankedPvmConfig.GROUP, "lastRaidSeen");
		if (raid.equals(seen))
		{
			return;
		}
		configManager.setConfiguration(RankedPvmConfig.GROUP, "lastRaidSeen", raid);
		if (seen == null || change == null || change == 0 || why == null || !why.isJsonObject())
		{
			return;
		}
		breakdown = new Breakdown(change, whyParts(why));
	}

	private static List<String[]> whyParts(JsonElement why)
	{
		List<Object[]> rows = new ArrayList<>();
		if (why == null || !why.isJsonObject())
		{
			return new ArrayList<>();
		}
		for (Map.Entry<String, JsonElement> e : why.getAsJsonObject().entrySet())
		{
			int v = (int) Math.round(e.getValue().getAsDouble());
			if (v != 0)
			{
				rows.add(new Object[]{label(e.getKey()), v});
			}
		}
		rows.sort((a, b) -> Integer.compare(Math.abs((Integer) b[1]), Math.abs((Integer) a[1])));
		List<String[]> parts = new ArrayList<>();
		for (Object[] r : rows)
		{
			int v = (Integer) r[1];
			parts.add(new String[]{(String) r[0], (v > 0 ? "+" : "") + v});
		}
		return parts;
	}

	private static String label(String skill)
	{
		switch (skill)
		{
			case "spec use":
				return "Specs";
			case "switch speed":
				return "Switches";
			case "rank settling":
				return "More raids counted";
			default:
				return skill.isEmpty() ? skill : Character.toUpperCase(skill.charAt(0)) + skill.substring(1);
		}
	}

	static Integer floorOf(List<Object[]> ladder, String tier)
	{
		if (ladder == null || tier == null)
		{
			return null;
		}
		for (Object[] row : ladder)
		{
			if (tier.equals(row[0]))
			{
				return (Integer) row[1];
			}
		}
		return null;
	}

	private static List<Object[]> ladderFrom(JsonElement el)
	{
		if (el == null || !el.isJsonArray())
		{
			return null;
		}
		List<Object[]> out = new ArrayList<>();
		for (JsonElement row : el.getAsJsonArray())
		{
			out.add(new Object[]{row.getAsJsonArray().get(0).getAsString(), row.getAsJsonArray().get(1).getAsInt()});
		}
		return out;
	}

	private void requestLinkCode()
	{
		String s = secret;
		if (s == null || !config.uploadRooms())
		{
			return;
		}
		api.newLinkCode(s, res ->
		{
			if (res != null && res.has("link_code"))
			{
				panel.showLinkCode(res.get("link_code").getAsString());
			}
		});
	}

	private static String str(JsonObject o, String k)
	{
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : null;
	}

	private static Integer num(JsonObject o, String k)
	{
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsInt() : null;
	}

	/** Upload one room; if it can't be sent now, keep it in plugin-data/pending and try again later (up to 7 days). */
	private void upload(String name, String json)
	{
		String s = secret;
		if (s == null)
		{
			executor.submit(() -> savePending(name, json));
			return;
		}
		api.uploadRoom(s, json, res ->
		{
			if (res == null)
			{
				executor.submit(() -> savePending(name, json));
			}
			else if (res.has("refused"))
			{
				panel.showStatus(res.get("refused").getAsInt() == 409
					? "This room wasn't sent: this PC has already uploaded for 5 characters."
					: "The server didn't accept this room, so it won't count toward your rank.");
			}
			else
			{
				executor.submit(this::sendPending);
				refreshMe();
				if (!api.isClosed() && res.has("rank_updating") && res.get("rank_updating").getAsBoolean())
				{
					// the server re-rates a few minutes after the raid (once Combat Logger's upload is on runelogs): check back
					panel.showStatus(updatingText("waiting"));
					// ask our server every 15 s (from 25 s) until the server says the update is done, at most 25 minutes
					stopUpdatePoll();
					updatePoll = executor.scheduleAtFixedRate(this::refreshMe, 25, 15, TimeUnit.SECONDS);
					checkBacks.add(executor.schedule(this::stopUpdatePoll, 25, TimeUnit.MINUTES));
				}
			}
		});
	}

	private void stopUpdatePoll()
	{
		ScheduledFuture<?> p = updatePoll;
		updatePoll = null;
		if (p != null)
		{
			p.cancel(false);
		}
	}

	private void savePending(String name, String json)
	{
		try
		{
			Filepath dir = getPluginDirectory().join("pending");
			dir.createDirectories();
			dir.join(name).write(json);
		}
		catch (Exception e)
		{
			log.warn("Ranked PvM could not keep {} for later", name, e);
		}
	}

	/** Runs off the client thread. Resends rooms that failed earlier; drops ones older than 7 days. */
	private void sendPending()
	{
		String s = secret;
		if (s == null || !config.uploadRooms())
		{
			return;
		}
		try
		{
			Filepath dir = getPluginDirectory().join("pending");
			if (!dir.exists())
			{
				return;
			}
			List<Filepath> files;
			try (Stream<Filepath> st = dir.walk(1))
			{
				files = st.filter(Filepath::isFile).collect(Collectors.toList());
			}
			for (Filepath f : files)
			{
				FileTime t = f.getLastModifiedTime();
				if (System.currentTimeMillis() - t.toMillis() > PENDING_MAX_AGE_MS)
				{
					f.deleteIfExists();
					continue;
				}
				String json;
				try (BufferedReader in = f.openBufferedReader())
				{
					json = in.lines().collect(Collectors.joining("\n"));
				}
				api.uploadRoom(s, json, res ->
				{
					if (res != null)
					{
						executor.submit(() ->
						{
							try
							{
								f.deleteIfExists();
							}
							catch (Exception e)
							{
								log.debug("Ranked PvM could not remove a sent room", e);
							}
						});
					}
				});
			}
		}
		catch (Exception e)
		{
			log.warn("Ranked PvM could not resend kept rooms", e);
		}
	}

	/**
	 * The room's official time starts before the end by the "Duration" in the Challenge complete line. Hits before that
	 * (walking in, the previous room's leftovers) are dropped, so totals match Combat Logger / runelogs exactly.
	 */
	static void trimToOfficialTime(RoomRecord r)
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
	static Integer durationTicks(String d)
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
