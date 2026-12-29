# Changelog

Not yet on the Plugin Hub. Every change is in the [commit history](https://github.com/britainjwhite-png/ranked-pvm/commits/master).

## Unreleased

### 29 December 2026

- Tests: reading the end-of-room message, room times, trimming rooms to their official time, damage taken,
  the room map, party-rank signatures, and a real recorded room checked against Combat Logger.
- GitHub builds and tests the plugin on every push.
- [VALIDATION.md](VALIDATION.md): 15 rooms compared with Combat Logger, plus a script to check your own raids.
- After a raid the panel says the rank is updating, and checks back 3, 6, 12 and 22 minutes later.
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
