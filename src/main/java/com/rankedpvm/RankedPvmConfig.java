package com.rankedpvm;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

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
		keyName = "chatSummary",
		name = "Room summary in chat",
		description = "After each room, show your damage, specs used, damage taken and deaths in the chatbox."
	)
	default boolean chatSummary()
	{
		return true;
	}
}
