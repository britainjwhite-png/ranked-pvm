# Changelog

Not yet on the Plugin Hub. Every change is in the [commit history](https://github.com/britainjwhite-png/ranked-pvm/commits/master).

## Unreleased

### 1 January 2027

- Ranks update sooner after a raid, and the panel says what it's waiting for.
- When a raid isn't ranked, the panel gives the real reason within about 25 minutes: solo raid, damage not in the log, signed up under
  another name, or not found on runelogs. It used to take 90 minutes and always blame Combat Logger.
- The panel says why your SR moved with the last raid (e.g. "Damage -9, Specs +2"), how many of your recent raids were logged, and that it's preseason.
- On another character, the overlay and party no longer show the first one's rank.
- If the server doesn't know this PC any more, rooms that weren't sent yet are kept.
- *Room summary in chat* is off by default.
- Turning the plugin off stops all contact with the server at once. A room cut short by that is kept on your PC.
- *Delete my data* works with uploads off too, and only says it's done when the server confirms it.
- The upload setting and README now say what uploads are for (telling the server you raided), what linking Discord signs you up for,
  and that the server keeps the team's runelogs stats for raids it ranks.

### 31 December 2026

- Your past raids count straight away: turn uploads on and the server looks for the raids runelogs already has for you.
- Placement is clear: the panel and overlay say how many of the 6 raids you've done and which tier you're heading for.
- Recent raids in the panel, with the SR each one gave or took.
- *Copy my rank card* puts a picture of your rank on the clipboard, ready to paste into Discord.
- If a raid isn't ranked, the plugin says why: practice mode, a log that started late, a gap, or no Combat Logger.
- *Help* button. The Discord link is now a small offer for Taxpayers members instead of a code everyone sees.
- Setup checklist at the top of the side panel until you're ranked: Combat Logger on, live logging on, uploads on, first raid. It ticks itself off, and *Show me how* opens a picture guide. Once you're ranked, a single line warns you if Combat Logger is off.
- A chat message when you walk into the raid without a working Combat Logger, and one if a raid wasn't ranked.
- The on-screen rank uses the game's own font with a single thin shadow, so it's readable at small sizes. The size setting now scales the emblem; text never gets blurry or too small.

### 30 December 2026

- *Delete my data* button in the side panel: removes everything this PC has sent, and turns uploads off.
- Turning uploads off now clears the panel, the on-screen rank and party sharing straight away (your emblem, "< you" and the report card button used to stay). Headings with nothing under them are hidden.
- Alts and name changes work: one install can upload for up to 5 characters.
- Party ranks are checked with a key shipped in the plugin, so nothing contacts the server until uploads are on.
- When the server refuses a room for good, the panel says so instead of "can't reach the server", and it isn't sent again.
- Security: attack tests on a copy of the server found that typing a Taxpayers member's name into an upload could show their clan rank. Clan ranks and report cards now need the Discord link (`/link`). Also fixed: compression bombs, malformed requests, stalled clients, install floods from one address, and a full disk. See [SECURITY.md](SECURITY.md).
- [ROADMAP.md](ROADMAP.md) added.
- After a raid the plugin checks every 30 seconds (from 90 seconds) until the new rank is in, instead of at 3, 6, 12 and 22 minutes.
- New rank overlay with no box, in two styles (setting "Rank overlay style"): Badge, your emblem in a ring that fills toward the next tier with SR and tier under it, or Minimal, emblem, tier and SR on one line with a thin bar. Outlined text reads on any background. The SR change and where it came from show under it. Size is a setting, "Rank overlay size" (50-200%).

### 29 December 2026

- Tests: reading the end-of-room message, room times, trimming rooms to their official time, damage taken,
  the room map, party-rank signatures, and a real recorded room checked against Combat Logger.
- GitHub builds and tests the plugin on every push.
- [VALIDATION.md](VALIDATION.md): 15 rooms compared with Combat Logger, plus a script to check your own raids.
- After a raid the panel says the rank is updating, and checks back a few minutes later.
- Ranks show for everyone, linked to Discord or not. The panel says when a raid wasn't ranked because nobody in the
  team used Combat Logger.
- Fading "where your SR came from" breakdown on the overlay, the tier ladder in the panel, a "How ranks work" button,
  and a rank refresh every 10 minutes.
- Tier emblems in the overlay and the side panel.
- Optional rank overlay (hidden in the raid by default), "Open my report card", and opt-in party ranks with
  server-signed badges.
- Side panel and opt-in uploads to api.rankedpvm.com, with a 7-day retry queue.
- **Fix:** damage taken now counts every hitsplat on you except heals (poison, bleed and burn count), and only
  during the room's official time. Earlier builds got this wrong; comparing with Combat Logger found both bugs.
- **Fix:** walking through the Guardian room between rooms no longer saves an empty room.
- **Fix (dev client only):** a RuneLite GPU plugin check that could freeze the screen on black.
- First version: records your own stats in each TFA room and saves them to a file.
