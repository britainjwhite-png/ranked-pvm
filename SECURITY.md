# Security

## Reporting a problem

Please report security problems privately, not in a public issue:

- GitHub: the **Security** tab of this repository, then **Report a vulnerability**, or
- Discord: a direct message to **Downfall Os** in the Taxpayers OSRS clan Discord.

Say what you found and how to reproduce it. You'll get a reply within a few days, and credit in the changelog if you want it.

## What there is to protect

| Part | What it holds | How it's protected |
| --- | --- | --- |
| The plugin, on your PC | Your own room files, and an install key in `.runelite/plugin-data/ranked-pvm/install.json` | Uploads are off by default. Nothing about other players is recorded. The install key only lets someone upload rooms as your install, so don't share that file. |
| The upload server (`api.rankedpvm.com`) | Installs, the Discord account each is linked to, uploaded rooms, ranks | Described below. Its code is private, so this page lists what it does. |
| Party ranks | A teammate's rank shown in your party | Only from players who turned sharing on. Each rank is signed by the server, and the plugin checks the signature, that it's under 48 hours old and that it matches the teammate's in-game name. |

## What the server does

- **Keys:** each install gets a random key. The server keeps only its SHA-256 fingerprint, never the key itself.
- **Clan ranks and report cards** are shown only to an install linked, with `/link`, to the Discord account of that Taxpayers
  sign-up. Typing someone else's character name into an upload never unlocks their rank, report card or badge.
- **Public ranks** (players outside the clan) are worked out only from public raids on runelogs.com, so they show nothing
  that isn't already public.
- **Uploads are checked:** known rooms only, sensible lengths, rows of the right shape, numbers in range, short text fields,
  and damage that adds up to the hits listed. Anything else is refused.
- **Limits:** 60 uploads an hour per install, 5 new installs an hour per address and 1,000 an hour overall, at most 512 KB per
  upload. A compressed upload is never unpacked past 512 KB. A client that stalls mid-request is cut off after 20 seconds.
  Uploads pause if the server gets low on disk, and the plugin keeps the rooms on your PC and sends them later.
- **IP addresses** are never written down. The web server and the API keep no request logs. To limit new installs, the API
  holds an address in memory for one hour, and only when that address creates an install.
- **Backups:** the server is backed up weekly, and each backup is kept for 28 days.

## How it's tested

- **Attack tests** run against a throwaway local copy of the server, never the live one. They cover: claiming another
  player's name, with and without a linked Discord; compression bombs; deeply nested JSON, nonsense headers, huge numbers and
  overlong text; clients that stall mid-request; one address creating installs in a loop; filling the disk. Every attack is
  refused. These tests were written on 30 December 2026, and the problems they found were fixed the same day (see the
  changelog).
- **Plugin tests** run on every push (see the badge in the README), including forged, changed and expired party-rank badges.

## Known limits

- **Character names can't be proven.** The server has no way to confirm that an install's character name really belongs to
  whoever uses it. That's why clan ranks and report cards need the Discord link. For public ranks, someone claiming your
  name could see your public rank, but that rank comes only from public data.
- **The server code is private,** so this page is the description of what it does.
