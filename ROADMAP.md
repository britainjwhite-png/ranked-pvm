# Roadmap

Where Ranked PvM is going. Plans change with feedback, so treat everything after "Now" as intent rather than a promise.
Suggestions are welcome in [Issues](https://github.com/britainjwhite-png/ranked-pvm/issues).

## Now: The Fractured Archive (TFA)

- [x] Records your own stats in every TFA room, checked against Combat Logger ([VALIDATION.md](VALIDATION.md))
- [x] Skill rating (SR) and six tiers, from your logged raids
- [x] Rank right after a raid, with where the SR came from
- [x] Rank overlay in two styles, and opt-in party ranks
- [x] Security tests and [SECURITY.md](SECURITY.md)
- [ ] Test the rooms not yet seen in testing: Ezekiel, Dreadnoth and Dagon'hai
- [ ] Test a wipe, and leaving mid-room
- [ ] Submit to the RuneLite Plugin Hub

## Next

- **Match history:** your recent raids, each with its SR change and what moved it, plus your average stats per room.
- **Thrall upkeep as a coaching stat** on Taxpayers report cards. Tested for the rank and left out: once spellbook choice is
  taken out, it says nothing about raid speed, and counting it would penalise players on other spellbooks.
- **Rank without Combat Logger:** today a raid only counts if someone in the team used Combat Logger. Once enough players
  use Ranked PvM, its own recordings could rank a raid.

## Later

- **Colosseum and Inferno.** There aren't yet enough public logs to rank them fairly, so the plugin would first collect its
  own runs (including the Colosseum modifiers, which Combat Logger doesn't record) and judge them on fixed rules until there
  is enough data to compare players.
- **Other raids** after that.
- **Matchmaking:** finding teammates near your rank.

## Not planned

- **Anything during a fight.** No timers, attack counters, prayer hints or other help with mechanics. Everything is worked
  out after the room.
- **Information about other players** unless they chose to share it.
