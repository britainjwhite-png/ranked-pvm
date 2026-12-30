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
		description = "Save a file with your own stats after each Fractured Archive room. Nothing is sent anywhere."
	)
	default boolean saveRooms()
	{
		return true;
	}

	@ConfigItem(
		keyName = "uploadRooms",
		name = "Upload rooms for TFA ranks",
		description = "Send your own stats for each room to the Ranked PvM server (api.rankedpvm.com) so they count toward your TFA rank. Only your own stats are sent.",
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
		description = "An on-screen card with your tier, SR and progress to the next tier (needs uploads on).",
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

	@Range(min = 75, max = 200)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "cardSize",
		name = "Rank card size",
		description = "How big the rank overlay card is drawn (100% is the normal size).",
		position = 4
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
		return true;
	}
}
