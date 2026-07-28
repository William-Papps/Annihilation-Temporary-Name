# Milestone Two Report

## Delivered architecture changes

The original bounded observation/state/replay architecture was extended rather than replaced. Ordered state reduction now emits immutable transitions to a live analysis service. New common services provide decaying structured evidence, bounded retention, atomic config snapshots, alert aggregation, permission decisions, and a bounded notification outbox. Paper adds conservative loaded-chunk collision capture, asynchronous evidence/replay persistence, Adventure staff UI, commands, and a generic authenticated localhost event feed. The existing Node Discord bot subscribes to that feed.

## Checks connected

- Movement Prediction: ordinary movement and full-cube snapshots only; uncertainty, transition, velocity, and trusted-action guards.
- Timer: sustained five-second movement cadence with tick-health and uncertainty guards.
- Velocity: conservative response evidence after strong server horizontal velocity; shadow only.
- Invalid Ground: full-block foot-support claims only.
- Impossible Packet Values: sanitised constructor/parser invariant failures only.

Combat enforcement is disabled. No check can cancel a packet, teleport/set back, kick, ban, or dispatch punishment commands.

## Evidence format

Every finding is stored first as `plugins/AnnihilationAnticheat/evidence/<evidence-id>.json`. Schema `annihilation-shadow-evidence-v1` includes player/name/UUID, timestamp, check/version/result/severity, confidence/VL/evidence contribution/count, residual/uncertainty, packet sequence/tick, ping/jitter/tick health, class/team/phase/match, world/coordinates, velocity/teleport state, observed/legal values, replay ID, evidence ID, and explanation. Replays use the independent AAC1 codec under `replays/<replay-id>.aac`. Retention defaults to 168 hours.

## Alerts and Discord

Staff alerts are permission-gated Adventure components with configurable MiniMessage format/colours, detailed hover evidence, and `/ac inspect <player>` click action. Aggregation provides severity filtering, duplicate suppression, per-player/per-check cooldowns, and additional-trigger summaries.

The anticheat publishes structured events to a bounded in-memory outbox. A localhost, API-key-authenticated feed exposes them without importing Discord code. The existing Discord bot polls asynchronously, persists its last delivered cursor, creates grey/yellow/orange/red embeds, restricts role mentions, and advances only after successful delivery. Discord outage cannot block packet processing, staff alerts, or local persistence; overflow drops only the oldest notification and reports a metric.

## Files added or materially modified

- Common: evidence IDs/severity/context/envelope/policy/accumulator/repository, alert events/policy/aggregator/outbox/access, reloadable snapshots, packet anomaly and state transition types.
- Checks: `CheckEvidenceFactory`, `TimerCheck`, `VelocityResponseCheck`, `InvalidGroundCheck`, `ImpossiblePacketCheck`.
- Paper: `LiveAnalysisService`, `PaperCollisionSnapshot`, `ReplayCaptureService`, `ShadowStorageService`, `EvidenceJsonCodec`, `StaffAlertService`, `AlertFeedServer`; plugin lifecycle, command, packet ingress, configuration/resources, and permissions updated.
- API/game: player context request/API method, integration storage, typed Annihilation context bridge and soft dependency.
- Discord bot: `anticheatFeed.js` plus ready-time subscriber startup.
- Tests/docs: deterministic check and evidence pipeline suites; all operational documents updated.

## Verification and performance

The anticheat full `test build` succeeds under Java 21 with strict `-Xlint:all -Werror`. Added tests cover ordered live flow reaching Timer, evidence/replay IDs, impossible packet evidence, invalid ground, velocity response, severity filtering, permissions, duplicate suppression, aggregation, bounded queue overflow, and last-valid configuration reload semantics. The Discord source passes Node syntax validation. The existing Annihilation suite is run separately because it includes the typed composite API dependency.

The repeated 500,000-operation micro-probe measured simulation at 116.94 ns/op and 144.00 allocated bytes/op, and ordered state reduction with transition snapshots at 977.90 ns/op and 949.12 allocated bytes/op on the documented Ryzen 5 3600 host. Live collision capture, JSON persistence, staff fan-out, and Discord feed require a future representative match profile; no unsupported production performance claim is made.

## Remaining risks

See `KnownLimitations.md`. The largest risks are narrow collision coverage, unvalidated translated/non-native clients, incomplete explicit trusted-action registration for unusual future class mechanics, simplified replay collision, and lack of a high-population soak test. Evidence must be reviewed by a human and must not be treated as proof from a single alert.
