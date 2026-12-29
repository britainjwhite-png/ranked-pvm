package com.rankedpvm;

import static org.junit.Assert.assertEquals;

import java.util.HashSet;
import org.junit.Test;

/** The room map: each of the eight rooms has its own map region (from about 2,600 logged raids). */
public class TfaRoomsTest
{
	@Test
	public void eightRoomsEachWithItsOwnRegion()
	{
		assertEquals(8, TfaRooms.BY_REGION.size());
		assertEquals(8, new HashSet<>(TfaRooms.BY_REGION.values()).size());
	}

	@Test
	public void knownRegions()
	{
		assertEquals("Archive Guardian", TfaRooms.BY_REGION.get(16471));
		assertEquals("Bork", TfaRooms.BY_REGION.get(16727));
		assertEquals("Ocellus", TfaRooms.BY_REGION.get(16472));
	}

	@Test
	public void lobbyIsNotARoom()
	{
		// the raid lobby regions must never start a room recording
		assertEquals(null, TfaRooms.BY_REGION.get(16470));
		assertEquals(null, TfaRooms.BY_REGION.get(16474));
	}
}
