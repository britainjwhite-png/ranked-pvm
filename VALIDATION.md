# Does Ranked PvM record the right numbers?

Ranks are only fair if the numbers behind them are right. So every room Ranked PvM records was checked
against **Combat Logger**, a separate RuneLite plugin that logs the same fights and uploads them to
[runelogs.com](https://runelogs.com). The two plugins were written by different people and record
independently, so if they agree, the numbers are very likely right.

## The test

Three full Fractured Archive raids on 29 December 2026, 3 players each, with both plugins on. Five rooms
per raid, so 15 rooms. For each room, both sides were totalled over the room's official time only (the time
in the game's "Challenge complete" message), for the recording player:

- **ticks**: length of the room in game ticks (0.6 s)
- **damage** and **hits**: damage dealt to monsters, and how many hitsplats
- **taken**: damage taken, counting every hitsplat except heals (poison, bleed and burn count)
- **specs**: special attacks used
- **deaths**

## Results

One number means both plugins agree. "a vs b" means Ranked PvM recorded *a* and Combat Logger recorded *b*.

| Raid | Room | Ticks | Damage | Hits | Taken | Specs | Deaths |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Archive Guardian | 212 vs 211 | 1,279 | 109 | not saved* | 2 | 0 |
| 1 | Bork | 223 | 1,350 | 89 | not saved* | 3 | 0 |
| 1 | Moia | 192 vs 191 | 1,644 | 109 | not saved* | 3 | 0 |
| 1 | Xarth | 253 | 1,787 | 129 | not saved* | 4 | 0 |
| 1 | Ocellus | 735 | 11,873 | 322 vs 323 | not saved* | 6 | 0 |
| 2 | Archive Guardian | 192 vs 191 | 1,117 | 101 | 167 | 2 | 0 |
| 2 | Bork | 215 | 1,164 | 72 | 210 | 2 | 1 |
| 2 | Moia | 175 | 1,742 | 105 | 36 | 3 | 0 |
| 2 | Xarth | 177 vs 176 | 1,297 | 96 | 78 | 3 | 0 |
| 2 | Ocellus | 733 | 12,153 | 304 | 567 | 6 | 0 |
| 3 | Archive Guardian | 193 | 1,136 | 98 | 86 | 2 | 0 |
| 3 | Bork | 198 | 1,437 | 81 | 192 | 3 | 0 |
| 3 | Moia | 167 vs 166 | 1,885 | 109 | 43 | 3 | 0 |
| 3 | Xarth | 198 | 1,158 | 106 | 42 | 3 | 0 |
| 3 | Ocellus | 712 vs 711 | 11,924 | 305 vs 306 | 531 | 7 | 0 |

**Damage, specs and deaths agree in all 15 rooms** (52,946 damage in total). Damage taken agrees in all 10
rooms where it could be checked.

## The differences, and why

- **Ticks, 1 off in 6 rooms.** The game's message gives the room time in whole seconds ("2:07"), and
  Ranked PvM turns that into ticks. A whole second isn't a whole number of ticks, so it can come out one tick
  long. Combat Logger has the exact tick. This doesn't change any totals: damage still matched in all six rooms.
- **Hits, 1 short in 2 Ocellus rooms.** Both times it was a 0-damage block that landed on the same tick as
  the "Challenge complete" message, after Ranked PvM had stopped recording. No damage is lost, because a
  block does 0 damage.
- **\*Damage taken in raid 1.** Raid 1 was recorded by an early build that didn't save the type of each
  hitsplat, so it can't be recounted with the current rule. This comparison is how two damage-taken bugs were
  found and fixed on 29 December. The raid 1 build saved 828 for Ocellus where Combat Logger has 474: it
  counted hitsplats it shouldn't have, most likely heals. The raid 2 build left out poison, bleed and burn,
  and counted some hits from just before the room started. Raids 2 and 3 in the table are recounted from the
  saved hitsplats with the current rule. Raid 3 was recorded by the fixed build, and the damage taken it
  saved itself matches Combat Logger in all five rooms.

## Check it yourself

Anyone can repeat this with their own raids:

1. Raid with Ranked PvM and Combat Logger both on.
2. Copy the id at the end of each raid's runelogs link.
3. Run `python3 tools/compare_with_runelogs.py --rsn "Your Name" --rooms <your .runelite/plugin-data/ranked-pvm/tfa folder> <raid id> ...`

The three raids above are these runelogs raid ids (oldest first):
`48a7b9b2-e44c-4e9e-97c1-001b0c35eb4c`, `4c50af82-ec7a-4f72-b7a5-4935846fe680`,
`853d467c-5189-4b6f-94e3-28c0f6ca595d`. The raw data for each is public at
`https://api.runelogs.com/encounter/<raid id>`.

One real room (raid 3, Bork) is also saved in the tests (`src/test/resources/com/rankedpvm/bork-2026-12-29.json`),
and `RealRaidTest` checks the plugin's totals against Combat Logger's on every build.

## Not checked yet

- Ezekiel, Dreadnoth and Dagon'hai (the raids above didn't roll them)
- A wipe, and a raid where you leave mid-room
- Raids recorded on other people's PCs
