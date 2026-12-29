package com.rankedpvm;

import com.google.common.collect.ImmutableMap;
import java.util.Map;

/**
 * Map region of each Fractured Archive room, built from about 2,600 logged raids
 * (tool/ranked/room_map.json in the reports repo). Positions must be converted with
 * WorldPoint.fromLocalInstance first: inside the instance the client reports temporary map positions.
 */
final class TfaRooms
{
	static final Map<Integer, String> BY_REGION = ImmutableMap.<Integer, String>builder()
		.put(16471, "Archive Guardian")
		.put(16727, "Bork")
		.put(16216, "Moia")
		.put(16726, "Xarth")
		.put(16214, "Ezekiel")
		.put(16728, "Dreadnoth the Jellied")
		.put(16215, "Dagon'hai Trio")
		.put(16472, "Ocellus")
		.build();

	private TfaRooms()
	{
	}
}
