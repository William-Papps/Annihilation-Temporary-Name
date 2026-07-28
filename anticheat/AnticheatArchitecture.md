# Anticheat Architecture

## Production candidate

The deployed stack has three independent layers:

1. GrimAC 2.3.73 reconstructs client state and produces flag events.
2. `anticheat-bridge` enforces the targeted-prevention boundary, filters the
   exact check allowlist, applies Annihilation trusted actions, persists
   evidence, and presents grouped staff alerts.
3. The existing Node bot polls an authenticated loopback feed and delivers
   optional Discord notifications.

Grim is separately installed and is never shaded or copied into the project
jar. The bridge compiles against GrimAPI 1.2.4.0, the API embedded in the pinned
stable Grim release.

## Safety boundary and flag flow

Grim's asynchronous `FlagEvent` is subscribed at a late priority. The
subscriber cancels movement and unrelated events. Configured exact Reach and
FastBreak events may complete so Grim's own compensated check can cancel the
invalid packet. It extracts immutable player/check/verbose data and offers
allowlisted events to a bounded queue. No Bukkit world lookup, disk access, or
Discord work occurs on that callback. A separate final-priority subscription
cancels every Grim `CommandExecuteEvent`, including native alerts, logs,
webhooks, proxy messages, and arbitrary commands.

The Paper main thread drains at most the configured number of observations per
tick. It enriches each observation with class, team, phase, match, ping, and
trusted-action context. Applicable trusted actions suppress a finding rather
than broadly exempting a class. Accepted findings enter the existing decaying
evidence accumulator and a bounded in-memory repository.

Evidence JSON is queued to a single bounded writer and persisted before an alert
is eligible for publication. Staff and Discord aggregation have independent
cooldowns. A shared evidence ID links the disk record, hoverable staff alert,
`/ac inspect` output, and Discord embed.

Real Discord events must meet `discord.minimum-severity` and default to
`MEDIUM`. Movement must additionally reach
`discord.movement-minimum-score`, default 16, so isolated Grim `Simulation`
observations remain local while sustained evidence can still publish. This
extra gate does not apply to reach or fast-break. `/ac testalert` is an explicit
administrative exception that always enters the feed. The Node bot presents a
compact, plain-language embed with the severity, activity, player, game context,
map coordinates, evidence summary, and event ID; detailed engine diagnostics
remain in local evidence.

Every accepted raw finding is persisted before staff or Discord aggregation.
The default 10-second duplicate window, 10-second player cooldown, and
15-second check cooldown emit one initial notification and one later grouped
summary for a sustained stream rather than one message per flag.

## Defence in depth

The bridge applies global no-setback protection and per-check packet
permissions to every player, then refreshes Grim's cached permissions on join:

- `grim.nosetback`
- `grim.nomodifypacket.<check>` for every check except configured `Reach` and
  `FastBreak`

It also suppresses Grim's native alert and verbose permissions. Simulation and
checks outside the project allowlist are cancelled. If bridge initialisation
fails after Grim is found, the bridge disables Grim rather than leaving an
unreviewed enforcement-capable engine active.

This is prevent-and-report, not punishment. These controls are not permission
to enable Grim commands, kicks, bans, movement setbacks, or native webhooks.

## Annihilation integration

`anticheat-api` remains the stable boundary used by the game plugin. The game
publishes player class, team, phase, match ID, teleports, velocity, and exact
resource-regeneration mining actions. Entries are player-specific, typed,
bounded, expiring, and diagnostics retain their action IDs and reasons.

Trusted action mapping is deliberately narrow:

| Signal | Suppressing action families |
|---|---|
| `Simulation` | teleport, velocity, movement/collision modifier, movement ability |
| `Reach` | combat modifier |
| `FastBreak` | mining or block-interaction modifier |

See [AnnihilationExemptions.md](AnnihilationExemptions.md) for the audited map.

## Legacy modules

`anticheat-paper`, `anticheat-checks`, `anticheat-simulation`,
`anticheat-replay`, and `anticheat-testkit` are retained for regression research.
They are not runtime dependencies of `anticheat-bridge` and their plugin jar must
not be installed. `anticheat-api` and `anticheat-common` are packaged into the
bridge jar.
