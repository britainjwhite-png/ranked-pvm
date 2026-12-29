package com.rankedpvm;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything recorded about the local player in one room. Saved as JSON.
 * Only the local player's own data is kept: no other player's name, gear or position.
 */
class RoomRecord
{
	int formatVersion = 1;
	String content = "TFA";
	/** your own character name only */
	String rsn;
	String room;
	int region;
	long startedAtMillis;
	int firstTick;
	int lastTick;
	boolean completed;
	String officialDuration;
	String officialTotal;
	/** lastTick minus the official Duration; totals and hit lists start here */
	Integer officialStartTick;

	int damageDealt;
	int hitsDealt;
	int damageTaken;
	int deaths;

	/** [tick, npcId, amount] for each of your own hitsplats on an NPC */
	List<int[]> hits = new ArrayList<>();
	/** [tick, amount, hitsplatType] for each hitsplat on you; damageTaken counts everything but heals */
	List<int[]> hitsTaken = new ArrayList<>();
	/** [tick, animationId] whenever your animation changes */
	List<int[]> animations = new ArrayList<>();
	/** [tick, energyBefore, energyAfter] when special attack energy drops (0-1000) */
	List<int[]> specs = new ArrayList<>();
	/** tick, then the 14 worn item ids, whenever your gear changes */
	List<int[]> gear = new ArrayList<>();
	/** [tick, hp, prayer, specEnergy] once per tick */
	List<int[]> status = new ArrayList<>();
	/** ticks you died on */
	List<Integer> deathTicks = new ArrayList<>();
}
