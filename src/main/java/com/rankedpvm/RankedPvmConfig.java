package com.rankedpvm;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(RankedPvmConfig.GROUP)
public interface RankedPvmConfig extends Config
{
	String GROUP = "ranked-pvm";

	@ConfigItem(
		keyName = "saveRooms",
		name = "Save room logs",
		description = "Save a file with your own stats after each Fractured Archive room. This setting only writes files on your PC."
	)
	default boolean saveRooms()
	{
		return true;
	}

	@ConfigItem(
		keyName = "uploadRooms",
		name = "Upload rooms for TFA ranks",
		description = "Send your character name and your own record of each room to the Ranked PvM server (api.rankedpvm.com). It tells the server you raided, so your rank updates. The rank itself is worked out from the raid on runelogs, so you or a teammate also need the Combat Logger plugin. Nothing about other players is sent.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 0
	)
	default boolean uploadRooms()
	{
		return false;
	}

	@ConfigItem(
		keyName = "shareRank",
		name = "Share my rank with my party",
		description = "Send your own tier and SR to players in your RuneLite party who also use Ranked PvM. Nothing about anyone else is sent.",
		position = 1
	)
	default boolean shareRank()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show rank overlay",
		description = "Your tier emblem, SR and progress to the next tier on screen (needs uploads on).",
		position = 2
	)
	default boolean showOverlay()
	{
		return false;
	}

	@ConfigItem(
		keyName = "overlayInRaids",
		name = "Show overlay in the raid",
		description = "Keep the rank overlay on screen inside The Fractured Archive too.",
		position = 3
	)
	default boolean overlayInRaids()
	{
		return false;
	}

	enum RankStyle
	{
		BADGE("Badge"),
		MINIMAL("Minimal");

		private final String label;

		RankStyle(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	@ConfigItem(
		keyName = "cardStyle",
		name = "Rank overlay style",
		description = "Badge: your emblem in a ring that fills toward the next tier. Minimal: emblem, tier and SR on one line with a thin bar.",
		position = 4
	)
	default RankStyle cardStyle()
	{
		return RankStyle.BADGE;
	}

	@Range(min = 50, max = 200)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "cardSize",
		name = "Rank overlay size",
		description = "How big the emblem is drawn (100% is the normal size). Text stays at a readable size, and doubles from 150%.",
		position = 5
	)
	default int cardSize()
	{
		return 100;
	}

	@ConfigItem(
		keyName = "chatSummary",
		name = "Room summary in chat",
		description = "After each room, show your damage, specs used, damage taken and deaths in the chatbox."
	)
	default boolean chatSummary()
	{
		return false;
	}
}
