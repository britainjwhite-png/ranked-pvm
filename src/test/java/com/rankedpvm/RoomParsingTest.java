package com.rankedpvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.regex.Matcher;
import net.runelite.api.HitsplatID;
import net.runelite.client.util.Text;
import org.junit.Test;

/**
 * How the plugin reads the end-of-room chat line and turns its time into game ticks.
 * The chat lines below are copied from real RuneLite chat logs.
 */
public class RoomParsingTest
{
	private static Matcher complete(String chatLine)
	{
		Matcher m = RankedPvmPlugin.COMPLETE.matcher(Text.removeTags(chatLine));
		assertTrue("not read as a room end: " + chatLine, m.find());
		return m;
	}

	@Test
	public void readsRoomNameDurationAndTotal()
	{
		Matcher m = complete("Challenge complete: Bork. Duration: <col=ef1020>2:10</col>. Total: <col=ef1020>4:25</col>. Personal best: 1:36");
		assertEquals("Bork", m.group(1));
		assertEquals("2:10", m.group(2));
		assertEquals("4:25", m.group(3));
	}

	@Test
	public void readsANewPersonalBestLine()
	{
		Matcher m = complete("Challenge complete: Ocellus. Duration: <col=ef1020>9:16</col>. Total: <col=ef1020>21:55</col> (new personal best)");
		assertEquals("Ocellus", m.group(1));
		assertEquals("9:16", m.group(2));
		assertEquals("21:55", m.group(3));
	}

	@Test
	public void readsRoomNamesWithSpaces()
	{
		assertEquals("Archive Guardian", complete("Challenge complete: Archive Guardian. Duration: <col=ef1020>2:01</col>. Total: <col=ef1020>2:01</col>. Personal best: 1:26").group(1));
		assertEquals("Dreadnoth the Jellied", complete("Challenge complete: Dreadnoth the Jellied. Duration: <col=ef1020>2:20</col>. Total: <col=ef1020>8:13</col>. Personal best: 1:58").group(1));
	}

	@Test
	public void readsTimesWithHundredths()
	{
		// times can also be shown with hundredths of a second
		Matcher m = complete("Challenge complete: Xarth. Duration: <col=ef1020>2:16.20</col>. Total: <col=ef1020>10:33.60</col>.");
		assertEquals("2:16.20", m.group(2));
		assertEquals("10:33.60", m.group(3));
	}

	@Test
	public void everyRoomNameMatchesTheRoomMap()
	{
		for (String room : TfaRooms.BY_REGION.values())
		{
			assertEquals(room, complete("Challenge complete: " + room + ". Duration: <col=ef1020>1:00</col>. Total: <col=ef1020>5:00</col>.").group(1));
		}
	}

	@Test
	public void ignoresOtherMessages()
	{
		assertFalse(RankedPvmPlugin.COMPLETE.matcher("Your Bork kill count is: 12.").find());
		assertFalse(RankedPvmPlugin.COMPLETE.matcher("Challenge started: Bork.").find());
	}

	@Test
	public void turnsTimesIntoTicks()
	{
		// one game tick is 0.6 seconds
		assertEquals(Integer.valueOf(100), RankedPvmPlugin.durationTicks("1:00"));
		assertEquals(Integer.valueOf(198), RankedPvmPlugin.durationTicks("1:59"));
		assertEquals(Integer.valueOf(736), RankedPvmPlugin.durationTicks("7:21.60"));
		assertEquals(Integer.valueOf(0), RankedPvmPlugin.durationTicks("0:00"));
	}

	@Test
	public void rejectsTimesItCannotRead()
	{
		assertNull(RankedPvmPlugin.durationTicks(null));
		assertNull(RankedPvmPlugin.durationTicks(""));
		assertNull(RankedPvmPlugin.durationTicks("1:02:03"));
		assertNull(RankedPvmPlugin.durationTicks("a:bc"));
	}

	@Test
	public void trimKeepsOnlyTheOfficialRoomTime()
	{
		RoomRecord r = new RoomRecord();
		r.officialDuration = "0:06"; // 10 ticks
		r.lastTick = 110; // so the room officially starts on tick 100
		r.hits.add(new int[]{95, 1, 40}); // walking in: dropped
		r.hits.add(new int[]{100, 1, 25});
		r.hits.add(new int[]{108, 1, 30});
		r.hitsTaken.add(new int[]{99, 12, HitsplatID.DAMAGE_OTHER}); // before the start: dropped
		r.hitsTaken.add(new int[]{101, 7, HitsplatID.DAMAGE_OTHER});
		r.hitsTaken.add(new int[]{102, 3, HitsplatID.POISON});
		r.hitsTaken.add(new int[]{103, 20, HitsplatID.HEAL}); // heals never count as damage taken
		r.specs.add(new int[]{90, 1000, 500}); // before the start: dropped
		r.specs.add(new int[]{105, 500, 0});

		RankedPvmPlugin.trimToOfficialTime(r);

		assertEquals(Integer.valueOf(100), r.officialStartTick);
		assertEquals(55, r.damageDealt);
		assertEquals(2, r.hitsDealt);
		assertEquals(2, r.hits.size());
		assertEquals(10, r.damageTaken);
		assertEquals(3, r.hitsTaken.size()); // the heal stays in the list, it just doesn't add to damage taken
		assertEquals(1, r.specs.size());
	}

	@Test
	public void trimDoesNothingWithoutAnOfficialTime()
	{
		RoomRecord r = new RoomRecord();
		r.lastTick = 110;
		r.hits.add(new int[]{1, 1, 40});
		r.damageDealt = 40;
		r.hitsDealt = 1;
		RankedPvmPlugin.trimToOfficialTime(r);
		assertNull(r.officialStartTick);
		assertEquals(40, r.damageDealt);
		assertEquals(1, r.hits.size());
	}
}
