# Implementation Plan

## 24 July 2026 targeted-prevention amendment

The owner separately approved prevention for exact Reach and FastBreak while
retaining detection/logging and prohibiting punishment. This narrowly
supersedes the original Phase 2 requirement that every flag remain cancelled:

- Simulation and all unrelated flags remain cancelled.
- Configured Reach/FastBreak flags may complete so their pinned Grim packet
  cancellation runs.
- Every Grim command event remains cancelled, including alert, log, webhook,
  proxy, kick, ban, and arbitrary server commands.
- Global no-setback remains active; per-check no-packet-modification remains
  active for every check except configured Reach/FastBreak.
- Every accepted raw finding remains persisted; only staff/Discord
  notifications are grouped.

This amendment does not claim total prevention. Pinned Reach documents a
borderline packet-order gap, and FastBreak intentionally waits for accumulated
timing evidence. Live valid/invalid calibration remains required.

## July 2026 Grim bridge migration

The production candidate will be a new `anticheat-bridge` module. The existing
`anticheat-paper`, `anticheat-checks`, `anticheat-simulation`, and replay
modules are retained as a legacy research implementation but will not be
deployed. This prevents two engines from producing duplicate findings and
preserves the previous work for comparison.

### Phase 1 — audit and design

- Pin the latest stable official Grim artifact rather than an alpha/nightly.
- Compile only against the Grim API version embedded by that artifact.
- Record licensing, checks, trusted-action mappings, deployment, rollback, and
  live calibration requirements.
- Preserve `anticheat-api`, `TrustedActionRegistry`, player context, bounded
  evidence storage, staff presentation, and the authenticated local bot feed.

Gate: the architecture contains no punishment path and identifies every
external artifact by official URL, version, source tag, and checksum.

### Phase 2 — detection engine and safety boundary

- Add the Grim-dependent bridge plugin.
- Subscribe to the public async `FlagEvent`.
- Cancel every Grim flag before Grim increments its violation state or invokes
  punishment handling.
- Forward only `Simulation`, `Reach`, and `FastBreak`.
- Grant every connected player `grim.nosetback` and
  `grim.nomodifypacket` as defence in depth.
- Queue immutable flag observations for server-thread enrichment.

Gate: unrelated Grim checks are ignored, all flag events are cancelled, all
queues are bounded, and the legacy packet engine is absent from the deployed
artifact.

### Phase 3 — Annihilation context and trusted actions

- Continue publishing class, team, phase, match, teleport, velocity, and exact
  mining actions through `AnticheatIntegration`.
- Suppress `Simulation` during applicable bounded movement/teleport/velocity
  actions.
- Suppress `Reach` during applicable bounded combat actions.
- Suppress `FastBreak` only during applicable player-specific mining actions.
- Record suppression counters and recent action reasons for diagnostics.

Gate: trusted actions are player-specific, typed, short-lived, and cannot
become permanent class exemptions.

### Phase 4 — evidence and alerts

- Persist every accepted finding before notification.
- Reuse one evidence ID across disk, staff chat, and Discord.
- Make selected observation alerts visible in development configuration.
- Generate the local feed secret outside source control.
- Update the bot to accept the secret through environment or an untracked key
  file and to format the new Grim evidence.

Gate: Discord failure cannot block the server or remove local evidence.

### Phase 5 — verification and deployment

- Add unit tests for mapping, filtering, cancellation, trusted actions,
  accumulation, deduplication, queue overflow, configuration, feed
  authentication, and event-ID propagation.
- Build every Gradle module with warnings treated as errors.
- Run Discord tests.
- Stage only locally built project jars; document official third-party
  downloads separately.
- Complete the private live matrix before describing the bridge as calibrated.

Gate: automated verification passes and all unperformed live scenarios remain
explicitly incomplete.

Status on 24 July 2026: automated builds/tests and an isolated Paper startup
smoke test pass. Private legitimate-player, cheat-client, high-latency, low-TPS,
ability, reach, and mining sessions remain incomplete. The later approved
amendment adds targeted Reach/FastBreak action cancellation but does not change
that incomplete calibration status.

## Completed foundation

Java 21 modular build; typed trusted-action API; bounded ordered packet state; teleport/velocity tracking; tick and connection uncertainty; narrow 1.21.11 simulator; replay codec/runner; Paper/PacketEvents adapters; validated modular YAML; deterministic tests and micro-probes.

## Completed shadow detection milestone

Live transition routing; conservative loaded-chunk/full-block collision capture; Movement Prediction, Timer, Velocity Response, Invalid Ground, and Impossible Packet Values checks; decaying evidence accumulation; JSON persistence/retention; bounded replay capture; Adventure staff alerts; evidence/profile/replay commands; permission filtering; duplicate/player/check aggregation; bounded notification outbox; authenticated generic localhost event feed; Discord bot embeds; game class/team/phase/match context bridge. SHADOW only, with no gameplay interference or punishments.

## Completed correction foundation

Maturity-gated alert safety; movement false-positive audit; sanitized calibration JSONL; position-packet cadence correction; post-travel velocity reconstruction; conservative unsupported-state handling; typed Annihilation teleport/velocity/resource integration; bounded historical player reach; ordered mining packets and pre-break cache; Paper break-progress delegation; separate family profiles; runtime stage metrics; combat/mining ground-truth tests. All remain experimental.

## Next: fidelity and field validation

1. Capture native 1.21.11 movement traces across ordinary terrain, latency/loss profiles, and every movement-heavy class.
2. Register explicit trusted-action windows for unusual class mechanics not fully described by outbound teleport/velocity packets.
3. Add exact collision-shape and fluid/climbable modes one at a time, retaining inconclusive fallbacks.
4. Run high-population match profiling and Discord-outage/packet-flood soak tests; tune bounds from measurements.
5. Add disk-backed profile indexing and richer replay inspection without coupling replay to Discord.

## Deferred

Historical world occlusion, non-player reach history, complete inventory transactions, fluids/climbables/partial collision physics, and native trace collection remain open. Automatic bans, kicks, setbacks, and other punishment systems remain prohibited until separate evidence, review, and owner approval milestones are defined.
