# Rank Progression

## Currency boundary

The plugin owns exactly two player XP ledgers:

- **Kit XP** remains the existing integer `players.<uuid>.xp` value. `/xp`,
  `/givexp`, class purchases, support rewards, and the existing balance messages
  continue to use it.
- **Rank XP** is the new lifetime `long` value at
  `players.<uuid>.rank_xp`. It is never spent. `/rank`, `/rankadmin`, rank
  calculation, rank-up presentation, match Rank XP and rank-based class access
  use only this value.

Neither ledger reads Bukkit experience, level, orbs, or scoreboards. The
version-3 player-data write adds `rank_xp` with a zero default and deliberately
does not copy either the old kit `xp` value or the dormant legacy `rankPoints`
field.

## Rank thresholds

| Rank | Lifetime Rank XP |
|---|---:|
| Novice I | 0 |
| Novice II | 500 |
| Novice III | 1,250 |
| Knight I | 2,500 |
| Knight II | 4,500 |
| Knight III | 7,000 |
| Elite I | 10,500 |
| Elite II | 15,000 |
| Elite III | 21,000 |
| Champion I | 30,000 |
| Champion II | 42,500 |
| Champion III | 60,000 |
| Master I | 85,000 |
| Master II | 120,000 |
| Master III | 170,000 |
| Grandmaster I | 240,000 |
| Grandmaster II | 340,000 |
| Grandmaster III | 480,000 |
| Ascendant I | 680,000 |
| Ascendant II | 950,000 |
| Ascendant III | 1,300,000 |
| Annihilator | 1,500,000 |

Rank XP may continue through the positive `long` range after Annihilator.

## Default match rewards

All values live under `rank-xp` in `progression.yml`.

| Event | Rank XP |
|---|---:|
| Enemy player kill | 18 |
| Assist | 8 |
| Own-Nexus defensive bonus | 7 |
| Actual enemy Nexus health removed | 3 per health |
| Per-player Nexus damage cap | 90 per match |
| Enemy Nexus destroyed, active attacking teammate | 25 |
| Enemy Nexus final hit | 25 |
| Eligible match completion | 25 |
| Match win | 100 |
| Match loss | 40 |
| Meaningfully active minute | 2 |
| Active-play cap | 50 per match |
| Overall cap | 750 per match |

Repeated kills of one victim within ten minutes use 100%, 100%, 50%, 50%,
then 0%. Fractional scaled rewards round down. Assists use the contributor's
share of all recent tracked player damage within ten seconds; exactly 20% is
eligible.

## Match eligibility

`RankMatchService` snapshots configuration and participants at match start.
It owns duplicate-death guards, per-killer victim histories, recent damage,
Nexus hit identities, category breakdowns, result idempotency and both caps.
The existing authoritative death, Nexus and match-end handlers submit only
validated outcomes.

The current project has no AFK service or spectator state machine. The
production adapter therefore treats movement accumulated beyond 0.5 blocks,
combat, successful mining, Nexus damage, and non-cancelled tagged class-item
interaction as activity. One action keeps the player active for the configured
60 seconds. Completion requires five minutes of play and at least 50% active
time. Those two values are explicit private-server policy, not claims about
Shotbow.

Spawn-region kills and deaths inside the configurable 15-second match-session
respawn window award no kill Rank XP. The defensive area reuses each team's
typed Nexus location and Defender's existing 50-block Nexus radius instead of
creating another region.

## Commands and events

- `/rank [player]` — `annihilation.command.rank`, default everyone.
- `/rankadmin get|add|remove|set <player> [amount]` —
  `annihilation.rank.admin`, default operators.
- `/xp` and `/givexp` remain kit-XP-only.

`PlayerRankXpChangeEvent` is cancellable and fires before a committed change.
`PlayerRankUpEvent` observes the committed rank transition. A same-player
recursive Rank XP modification from either event is rejected.

Novice through Champion and tier-II/III promotions are private. Entering
Master I, Grandmaster I or Ascendant I is globally announced by default;
Annihilator has a separate global announcement. Sound, title and announcement
switches are configurable.

## Manual verification still required

- Two-client kill, repeat-kill, assist and own-Nexus defensive geometry.
- Five-minute active/idle match reward behavior and end breakdown.
- Nexus Phase-5 two-health accounting and destruction team audience.
- Rank-up title/sound and global announcement presentation.
- Rank-based class access after crossing an unlock threshold.

The warning-enabled clean composite build passes 730 Java tests. All nine
Discord-bot tests also pass. An isolated Paper 1.21.11 test migrated a copy of
the live schema-2 player data, preserved a selected profile's 9,505,015 kit XP,
added 500 Rank XP with `/rankadmin`, restarted, and displayed the stored
offline profile as Novice II through `/rank`. The exact final plugin JAR loaded
40 classes and shut down cleanly through RCON without error, severe, or
exception log entries.
