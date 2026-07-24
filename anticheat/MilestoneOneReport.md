# Milestone One Report

Status: implementation milestone complete for offline/state foundations; not production-ready and not suitable for automatic punishment.

## Architecture created

The independent Java 21 Gradle project contains API, common state, versioned simulation, checks, replay, testkit, and Paper adapter modules. Dependencies point inward and the public API contains no Bukkit or PacketEvents types. Packet observations are immutable, connection-epoch scoped, monotonically sequenced, and accepted through bounded per-player mailboxes.

## Dependencies and licences

- Paper API 1.21.11 is compile-only.
- PacketEvents 2.13.0 is compile-only and required as a separate server plugin.
- JUnit Jupiter 5.13.4 is test-only.
- Paper, PacketEvents, Grim, Folia, Prismarine, and Minecraft licensing/provenance are recorded in `AnticheatResearch.md`.
- No Grim or other anticheat source/constants were copied.
- The project itself has no selected licence; do not distribute publicly until reviewed.

## Files changed in AnnihilationPlugin

None. The anticheat was created as a sibling project. The existing suite was run as a compatibility gate only.

## Public integration API

`AnticheatIntegration` exposes typed, bounded concepts for teleports, velocity, movement/collision modifiers, ability windows, forced rotation, inventory actions, block interaction modifiers, trusted server actions, and risk queries. Actions carry source, lifetime, scope, expiry, application state, and revocable handles. There is no generic player-wide check disable method.

The API is registered through Paper's services manager. AnnihilationPlugin integration is intentionally a later, explicit change after live state capture exists.

## Check implemented

`movement-prediction/1.21.11-m1` compares observed movement with a deterministic legal candidate envelope for the narrow supported ground/air/full-block model. Teleport matches return `EXEMPT`; transitions, unavailable collision, and high uncertainty return `INCONCLUSIVE`. The check produces structured evidence and has no enforcement path.

## Checks still in research

Timer/cadence, velocity response, no-fall/ground/step/fluid/climb/glide modules, historical reach, combat ordering, rotation support evidence, inventory/dig/place/use validation, and all unsupported collision/media states listed in `KnownLimitations.md`.

## False-positive protections

- Five-state results: `VALID`, `SUSPICIOUS`, `INVALID`, `INCONCLUSIVE`, and `EXEMPT`.
- Missing collision or unsupported physics never assumes air/solid and cannot punish.
- Lifecycle epochs prevent stale packets crossing reconnect/respawn/world transitions.
- Pending teleport and velocity are explicit bounded state, not broad time exemptions.
- Connection jitter/backlog and tick health are uncertainty inputs; Paper ping is not proof.
- Trusted integration actions are typed, attributed, bounded, expiring, and revocable.
- Non-finite/out-of-range values are rejected at model boundaries without logging raw payloads.
- Mailboxes and histories are bounded; overload degrades evidence rather than blocking the server.

## Test coverage

- Deterministic state ordering, producer-race ordering, capacity/backpressure, epoch transitions, teleport confirmation, velocity consumption, trusted-action expiry/capacity, tick degradation, physics candidates, replay determinism, and valid/impossible replay fixtures.
- Anticheat `gradle test`: all tests pass.
- Existing AnnihilationPlugin suite: 690 tests, 0 failures, 2 intentionally skipped.

## Performance measurements

On the documented local Java 21 workstation: narrow simulation 125.13 ns/op and 144.00 bytes/op; state reduction 542.99 ns/op and 280.23 bytes/op across 500,000 operations. These are synthetic micro-probes only. Full context and unmeasured live costs are in `Performance.md`.

## Unsupported mechanics and live tests

The live check pipeline, collision/effect snapshots, partial blocks, fluids, special surfaces, vehicles, elytra, translated protocols, Folia, combat, interaction, evidence persistence, staff investigation, and enforcement are unsupported. Native 1.21.11 packet captures and real-player tests must cover latency, jitter, loss, bursts, stalls, chunk changes, teleports, forces, effects, every audited Annihilation class, map mobility, and proxy behavior.

## Why it must not ban

The simulator covers only a small physics subset, exact constants and packet ordering still need capture verification, the live adapter intentionally does not run the check, and no false-positive data exists from real matches. Automatic bans are both disabled and unimplemented. The next safe step is world-state capture plus shadow-mode evidence, not enforcement.
