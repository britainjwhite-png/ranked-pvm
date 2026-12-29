package com.rankedpvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import net.runelite.api.HitsplatID;
import org.junit.Test;

/**
 * A real room recorded by the plugin (Bork, 29 Dec 2026, 3-player raid; only the recording player's own data is in it).
 * The expected numbers come from the same room on runelogs.com, logged independently by Combat Logger.
 * See VALIDATION.md for all 15 rooms.
 */
public class RealRaidTest
{
	// runelogs, same room: official time 198 ticks, 1,437 damage in 81 hits, 192 damage taken, 3 specs, 0 deaths
	private static final int RL_TICKS = 198;
	private static final int RL_DAMAGE = 1437;
	private static final int RL_HITS = 81;
	private static final int RL_TAKEN = 192;
	private static final int RL_SPECS = 3;

	private static RoomRecord load() throws Exception
	{
		try (Reader in = new InputStreamReader(RealRaidTest.class.getResourceAsStream("bork-2026-12-29.json"), StandardCharsets.UTF_8))
		{
			return new Gson().fromJson(in, RoomRecord.class);
		}
	}

	@Test
	public void recordingMatchesCombatLogger() throws Exception
	{
		RoomRecord r = load();
		assertEquals("Bork", r.room);
		assertTrue(r.completed);
		assertEquals(Integer.valueOf(RL_TICKS), RankedPvmPlugin.durationTicks(r.officialDuration));
		assertEquals(RL_DAMAGE, r.damageDealt);
		assertEquals(RL_HITS, r.hitsDealt);
		assertEquals(RL_TAKEN, r.damageTaken);
		assertEquals(RL_SPECS, r.specs.size());
		assertEquals(0, r.deaths);
	}

	@Test
	public void trimmingTheRealRoomAgainChangesNothing() throws Exception
	{
		RoomRecord r = load();
		RankedPvmPlugin.trimToOfficialTime(r);
		assertEquals(RL_DAMAGE, r.damageDealt);
		assertEquals(RL_HITS, r.hitsDealt);
		assertEquals(RL_TAKEN, r.damageTaken);
		assertEquals(RL_SPECS, r.specs.size());
	}

	@Test
	public void hitsFromBeforeTheRoomStartAreDropped() throws Exception
	{
		// the real room plus made-up hits from walking in, a few ticks before the official start
		RoomRecord r = load();
		int start = r.lastTick - RankedPvmPlugin.durationTicks(r.officialDuration);
		r.hits.add(0, new int[]{start - 3, 1, 50});
		r.hitsTaken.add(0, new int[]{start - 2, 15, HitsplatID.DAMAGE_OTHER});
		r.specs.add(0, new int[]{start - 5, 1000, 500});
		RankedPvmPlugin.trimToOfficialTime(r);
		assertEquals(Integer.valueOf(start), r.officialStartTick);
		assertEquals(RL_DAMAGE, r.damageDealt);
		assertEquals(RL_HITS, r.hitsDealt);
		assertEquals(RL_TAKEN, r.damageTaken);
		assertEquals(RL_SPECS, r.specs.size());
	}

	@Test
	public void everyRowHasTheWidthTheServerAccepts() throws Exception
	{
		// the server rejects uploads whose rows are the wrong width (server/api/tfa_api.py)
		RoomRecord r = load();
		r.hits.forEach(h -> assertEquals(3, h.length));
		r.hitsTaken.forEach(h -> assertEquals(3, h.length));
		r.animations.forEach(a -> assertEquals(2, a.length));
		r.specs.forEach(s -> assertEquals(3, s.length));
		r.gear.forEach(g -> assertEquals(15, g.length));
		r.status.forEach(s -> assertEquals(4, s.length));
	}
}
