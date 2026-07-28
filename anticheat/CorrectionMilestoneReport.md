# Technical Correction Milestone Report

## Safety result

The server remains hard-locked to `SHADOW`. Configuration validation rejects punishments, and the code contains no setback, kick, ban, command-dispatch, or automatic punishment path. Check maturity is code-owned: `EXPERIMENTAL`, `SHADOW_VALIDATED`, and `ENFORCEMENT_ELIGIBLE`. Every live check is currently `EXPERIMENTAL`; none may produce ordinary staff or Discord alerts unless the respective explicit `include-experimental` setting is enabled. Both defaults and the installed server configuration are false. Raw evidence and calibration traces remain available.

## Original movement false positives

The full packet-to-alert trace is in [MovementFalsePositiveAudit.md](MovementFalsePositiveAudit.md). The principal defects were rotation-only packets advancing spatial history, multiple packet intermediates being treated as complete client ticks, packet arrival time standing in for simulation time, raw measured displacement being reused as post-travel velocity, fixed ordinary friction being applied near special blocks, and incomplete pose/effect/attribute/class state. Synthetic fixtures shared several of those assumptions and did not establish legitimacy.

Corrections now preserve rotation-only state without advancing position, require exactly one server-tick cadence and a conservative packet interval for prediction, return `INCONCLUSIVE` for bursts/gaps/missing position, reconstruct post-travel velocity in the correct gravity/drag/friction order, reject unsupported attributes/poses/effects/materials/chunks, and scope typed actions by evidence domain. Arrival-rate Timer and standalone Invalid Ground are disabled by default until native trace validation.

## Movement status

The prediction engine generates plausible input candidates where input is absent and compares received movement with the closest deterministic candidate envelope. It is live only for ordinary standing Survival/Adventure movement over available full-cube/default-friction geometry with default movement, step-height, gravity, and walk-speed state. Missing critical state is `INCONCLUSIVE`.

Movement checks live as experimental raw evidence: narrow candidate prediction and confirmed server-velocity response. Timer and standalone invalid-ground code remain available for calibration but default off. Fluids, climbables, special friction, partial collision, crawling, gliding, vehicles, and arbitrary ability physics are not supported. Legitimate/synthetic coverage and open gates are recorded in [TraceValidationMatrix.md](TraceValidationMatrix.md); constant provenance is in [PhysicsConstants.md](PhysicsConstants.md).

## Historical reach

Client `INTERACT_ENTITY/ATTACK` packets are distinct from projectile, ability, environmental, or server-created Bukkit damage. A bounded 40-tick player history stores tick, ordered packet sequence, position, standing dimensions, pose, eye height, rotation, world, teleport/velocity state, and entity validity. The attack path selects plausible victim snapshots from a bounded six-tick window, constructs the attack-time eye/look ray, performs slab ray/AABB intersections, applies the live entity-interaction-range attribute or exact registered range modifier, and checks current solid-block occlusion. One credible non-occluded legal reconstruction prevents evidence. A ray miss remains inconclusive if any plausible historical box is within legal eye-to-box range; if every plausible box is beyond that range, the closest-point lower bound proves the attack impossible regardless of stale rotation and creates experimental reach evidence. Transitions, teleports, velocity, degraded TPS, high uncertainty, unresolved combat actions, and missing target history remain inconclusive.

Tests pass for legal reach, clearly excessive reach, mixed legal/illegal reconstructions, a nearby stale-rotation ray miss, a distant ray miss that is outside every possible legal range, occlusion, and teleport-adjacent uncertainty. Historical block snapshots, non-player living-entity history, live latency calibration, and native combat traces remain open, so reach is experimental.

## Mining state machine

PacketEvents start/abort/finish digging packets and hotbar-selection packets enter the same ordered mailbox as movement. A main-thread `BlockDamageEvent` cache preserves the original block/tool state before custom resource replacement. For every attempt the state machine retains exact player/world/block, block data, start tick/sequence, tool type/enchantments/durability, game mode, effects, relevant attributes, on-ground claim, Paper break progress, interaction range, line of sight, teleports, tool changes, and typed modifiers.

Expected duration delegates to Paper 1.21.11 `Block#getBreakSpeed(Player)`, whose documented result is progress per tick through tools, enchantments, effects, water, and current player state. Registered exact speed bounds are applied; Creative and authorized instant breaks are exempt. Resource replacement, unsupported phase/custom rules, tool ambiguity, unavailable chunks/worlds, transitions, degraded ticks, and high uncertainty are inconclusive. Evidence exists for stable no-start, mismatched target, confirmed range/occlusion, and finish before the earliest legal server tick. Tests listed in the trace matrix pass; native mining calibration remains required.

## Annihilation compatibility

The API now includes exact `MiningModifierRequest` and `CombatModifierRequest` actions plus movement types for gravity, friction, fall exemption, rooting, dash, grapple, launch pad, swap, and vehicle state. Requests carry the player UUID, source mechanic/match, bounded lifetime, typed expected effect, and maximum numeric bounds. The registry assigns every action a unique action ID, start tick, expiry tick, monotonic-time window, and automatically expiring handle; calibration captures include those IDs and tick windows.

The game plugin publishes class/team/phase/match context, exact Bukkit player teleport destinations, exact player velocity vectors, and exact infinite-resource block regeneration actions. Teleport and velocity actions are short-lived and only relevant movement domains become inconclusive; unrelated inventory/mining actions no longer disable movement checks. Direct per-class traces are still required before custom physics can be simulated instead of conservatively marked inconclusive.

## Evidence and alert behavior

Movement, combat, mining, and packet families have independent profiles with observation, suspicious, invalid, inconclusive, valid, repetition, confidence, severity, decaying evidence, and recent consistency. Raw findings persist through the bounded writer. Alerts are aggregated and include observed values, legal behavior considered, explanation, confidence, repetition, uncertainty, modifiers, family, and maturity. Discord channel `1526791242560569357` is preserved. `anticheat.include-experimental: false` and staff `include-experimental: false` suppress all current check alerts by default.

## Performance

The correction microprobe on 15 July 2026 (Java 21, Ryzen 5 3600) measured 200,000 one-candidate reach evaluations at **233.84 ns/op** and 200,000 legal mining start/finish cycles at **685.85 ns/cycle**. These neutral numbers exclude Bukkit world access. `/ac health` now reports live averages for movement simulation, collision capture, reach, mining, combat history, evidence work, and alert generation. Packet callbacks still perform no Bukkit world access and use bounded mailboxes; combat history is 40 ticks, mining pre-break cache 256 entries, movement diagnostics 10,000 samples/session, replay 96 frames, and evidence/outbox/storage queues are bounded. Live p95/p99 and population soak results remain required.

## Files and tests

Changes span all anticheat modules: maturity/family evidence, ordered attack/dig/tool observations, movement cadence/state corrections, versioned physics derivation, historical reach, mining state/cache/context, typed combat/mining API, calibration/debug commands, family profiles, stage metrics, maturity-aware staff/feed/Discord output, check configuration, catalogs, and documentation. The game project adds `AnticheatCompatibilityBridge` and infinite-resource mining publication.

New executable coverage includes reach reconstruction, mining sequencing and exceptions, physics velocity reconstruction, evidence-family isolation/decay, typed action bounds and timing metadata, and immutable ground-truth catalog membership. At report time, all 44 anticheat tests pass with no skips, failures, or errors; all 691 game tests pass with two pre-existing explicit skips and no failures or errors.

The follow-up reach correction preserves nearby stale-rotation cases as inconclusive, including mixed reconstruction sets where one missed target box remains geometrically legal. It now records experimental evidence when every plausible historical victim box is beyond the legal eye-to-box range, even if the look ray itself is stale. This closes the observed silent path without weakening uncertainty handling or enabling enforcement.

The production launcher rebuilt, tested, validated, and atomically deployed both plugin jars plus the verified PacketEvents 2.13.0 dependency. A final controlled Paper 1.21.11 boot of those exact deployed jars enabled PacketEvents, AnnihilationAnticheat, and AnnihilationPlugin without plugin errors, initialized all 40 classes and the Coastal world, reached `Done` in 29.932 seconds, and stopped cleanly with exit code 0. Console verification reported `SHADOW`, punishments disabled, zero evidence/notification backlog, Timer and Invalid Ground off, movement/velocity/packet/reach/mining experimental checks configured as intended, and the new stage metrics operational. The remaining Builder/map/resource-pack warnings predate and are unrelated to this correction.

## Remaining manual work and punishment decision

Required live work: collect every legitimate category, replay it without sustained evidence, collect synthetic traces independently, validate high latency/variable latency/low TPS, test all movement classes and forced movement, test high-speed/teleport-adjacent combat, test representative blocks/tools/effects and infinite mines, measure Bukkit ray/collision p95/p99, run packet-flood/Discord-outage tests, and soak a populated match.

`SHADOW_VALIDATED`: **none**. `ENFORCEMENT_ELIGIBLE`: **none**. Punishment must remain disabled because ordinary movement coverage is incomplete, reach lacks historical world/non-player reconstruction and native combat traces, mining lacks native inventory/block coverage, and no populated soak has established a defensible false-positive rate. Missing information continues to mean `INCONCLUSIVE`, not cheating.

Primary implementation references:

- [Paper 1.21.11 Block API](https://jd.papermc.io/paper/1.21.11/org/bukkit/block/Block.html)
- [Paper 1.21.11 Attribute API](https://jd.papermc.io/paper/1.21.11/org/bukkit/attribute/Attribute.html)
- [PacketEvents source](https://github.com/retrooper/packetevents)
