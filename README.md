# Ranked PvM

[![Build and test](https://github.com/britainjwhite-png/ranked-pvm/actions/workflows/build.yml/badge.svg)](https://github.com/britainjwhite-png/ranked-pvm/actions/workflows/build.yml)

Skill ranks for **The Fractured Archive**.

After each room, Ranked PvM records **your own** stats (damage, specs used, damage taken, deaths, gear switches) and
shows them in a side panel, along with your TFA rank: tier, SR, the change from your last raid and the SR to your next
tier. Ranks are worked out on the Ranked PvM server and update a few minutes after each raid. See [how TFA ranks work](https://rankedpvm.com/ranks/).

> **You need two plugins: Ranked PvM and [Combat Logger](https://runelite.net/plugin-hub/show/combat-logger).** A raid is ranked when you
> or a teammate in your RuneLite party logged all of it to runelogs with Combat Logger. The side panel has a checklist, and the
> [setup guide](https://rankedpvm.com/setup/) shows every click.

## Who gets what

| | Anyone with the plugin | Taxpayers clan members |
| --- | --- | --- |
| Your tier, SR and what to work on | yes | yes |
| Rank overlay and party ranks | yes | yes |
| Nightly report cards, full breakdowns and tips to improve | | yes |
| Clan ranks board | | yes |

No fight help of any kind: no mechanics, timers, warnings or advice. Your stats show once a room ends. The only thing that can stay on
screen in the raid is your own rank, if you turn that on.

## Features

- **Side panel:** your tier and SR, SR from your last raid, SR to the next tier, best skill and what to work on, the tier ladder, your last room.
- **Recent raids:** your last five, with the SR each one gave or took.
- **Copy my rank card:** a picture of your rank for Discord. It's made on your PC and goes to the clipboard, nowhere else.
- **Where your SR came from:** after a rank update, the overlay briefly shows how each skill moved your SR.
- **Rank overlay** (optional, off by default): your tier emblem and SR on screen; hidden in the raid unless you turn that on.
- **Party ranks** (optional, off by default): if you turn on *Share my rank with my party*, players in your RuneLite party who
  also use Ranked PvM see your tier and SR. Ranks are signed by the server, so a typed-in rank won't show.
- **Open my report card** (Taxpayers): opens your latest nightly report card.
- **How ranks work:** the six tiers, what counts and how to climb.
- **Room logs:** a file per room in `.runelite/plugin-data/ranked-pvm/tfa/` on your PC.

## How it's built, and how it's checked

Ranked PvM is written by Downfall Os with **Claude Code**, Anthropic's AI coding tool. We'd rather say that up
front. What should give you confidence is the checking, which you can see and repeat yourself:

- **Checked against Combat Logger.** 15 rooms from 3 full raids were compared with the same rooms logged independently
  by the Combat Logger plugin on runelogs.com. In all 15, damage, specs and deaths agree exactly. The few small differences
  are explained in [VALIDATION.md](VALIDATION.md), along with a script to check your own raids.
- **Unit tests on every change.** GitHub builds the plugin and runs the tests on every push (the badge above). They
  cover reading the end-of-room message, trimming each room to its official time, how damage taken is counted, the
  room map, and the party-rank signatures. One test runs a real recorded room and checks it against Combat Logger.
- **Tested in game** by the author before each release. Automated tests can't replace that.
- **Built to RuneLite's rules.** [AGENTS.md](AGENTS.md) comes from RuneLite's [example-plugin](https://github.com/runelite/example-plugin) template: it's RuneLite's own guidance for AI coding tools, and the
  plugin follows it.
- **Every change is logged** in [CHANGELOG.md](CHANGELOG.md), including the bugs that checking found. What's coming is in
  [ROADMAP.md](ROADMAP.md), and how the server is protected and tested is in [SECURITY.md](SECURITY.md).
- **Open to review.** The code is here to read. Bug reports and questions are welcome in
  [Issues](https://github.com/britainjwhite-png/ranked-pvm/issues).

## What is uploaded, and where

Uploads are **off by default**. Turn on *Upload rooms for TFA ranks* to send rooms to `https://api.rankedpvm.com`.

- **What it's for:** it tells the server who raided and when, so your rank updates soon after. Your rank is worked out from the raid on
  runelogs, not from these numbers.
- **Sent:** your own room record: room name and time, your character name, your damage, hits, specs, damage taken, deaths,
  gear item ids, attack animations, and HP/prayer/spec energy per tick.
- **Never sent:** anything about other players (names, gear, positions), chat, your account details.
- **Your character name** is sent as soon as uploads are on, so raids runelogs already has for you can be ranked right away.
- **Linking** (Taxpayers members only): press *Get my link code* for a 6-letter code; typing `/link CODE` in the Taxpayers Discord ties this PC to your Discord
  account. **That signs you up:** your rank goes on the clan's ranks board and your nightly report card is posted in the Discord, where members
  can see it. `/unlink` stops both. The server keeps only a fingerprint of this PC's key.
- **Your IP address** is seen by the server when you upload, as with any website. It is never written down or logged; to limit
  new installs, it's held in memory for an hour when it creates one. See [SECURITY.md](SECURITY.md).
- **Combat Logger:** to tick off the setup checklist, the plugin looks at whether Combat Logger is on and whether its *Allow Live
  Logging* switch is ticked. It never reads your runelogs key, and this never leaves your PC.
- **Party ranks** go over RuneLite's own party service, only to players in your party, and only if you turned sharing on.

### On the server

- **Kept:** each install's id; a SHA-256 fingerprint of its key (never the key itself); the character name it uploads
  for (up to 5, for alts and name changes); the Discord account it's linked to, if you linked; and your room records.
- **Not kept:** IP addresses (held in memory for an hour only when one creates an install). The web server and the API keep no request logs.
- **Checks on every upload:** the server refuses rooms it doesn't know, impossible lengths, rows of the wrong shape,
  and damage totals that don't add up to the hits listed. Each install can upload at most 60 rooms an hour.
- **Ranks** are worked out from public raids on runelogs.com, so a raid only counts if Combat Logger logged it. For those raids the
  server also keeps the stats runelogs shows for the rest of the team, because your play is judged against the team's. That comes from
  runelogs, never from this plugin.
- **Party badges** are signed by the server with a private key that never leaves it. The plugin checks the signature,
  that the badge is under 48 hours old, and that it matches the teammate's name.

To stop: turn uploads off. If you linked Discord, also type `/unlink` there. **To delete everything:** press *Delete my data* in the side panel. It removes your rooms, your
Discord link and this PC's key from the server straight away, and turns uploads off. Weekly backups drop it within 28 days.
The full privacy page is at [rankedpvm.com/privacy](https://rankedpvm.com/privacy/).

## Rules

Ranked PvM follows the RuneLite Plugin Hub rules and Jagex's third-party client guidelines: no in-fight indicators,
predictions or advice, and no data about other players unless they share their own rank.
