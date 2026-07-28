# Movement False-Positive Audit

Date: 15 July 2026. Scope: the deployed milestone-two live pipeline before correction. This document describes actual code, not intended behavior.

## Current deployment note

The detector described below is retained legacy research and is not deployed.
The current bridge uses pinned GrimAC 2.3.73. Real Discord output now requires
at least `MEDIUM` severity, and movement additionally requires decaying evidence
score 16 by default. Isolated movement findings remain available in local
evidence and LOW staff observations. This is a provisional noise-reduction
gate, not completed false-positive calibration.

## Executive finding

The movement alerts are not reliable. Synthetic replay tests exercised the same simplified assumptions as the simulator and therefore did not establish legitimacy. The dominant failure is that an accepted PacketEvents flying-family packet was treated as one complete Minecraft simulation step even when it omitted position or arrived in the same server tick as another movement packet. The resulting state pair is not necessarily a client-tick pair. A 0.03-block residual then produced evidence, and repeated ordinary mismatches accumulated into staff/Discord alerts.

All existing movement-related checks must be `EXPERIMENTAL`; their evidence may be retained for diagnosis but must not create ordinary staff or Discord alerts by default.

## Packet-to-alert trace

1. `PacketIngressListener.onPacketReceive` runs on the PacketEvents receive callback thread. It accepts every packet for which `WrapperPlayClientPlayerFlying.isFlying(packetType)` is true. This covers position, position/rotation, rotation-only, and ground/status variants.
2. A per-session sequence is allocated. Arrival `System.nanoTime`, current server tick, wrapper location, `hasPositionChanged`, `hasRotationChanged`, on-ground, and horizontal-collision are copied into an immutable `MovementObservation`.
3. The observation is offered to a bounded per-player mailbox. No Bukkit world access occurs on the packet thread.
4. The main server tick drains the mailbox in sequence. `OrderedPlayerState` forms `before` and `after` snapshots around each accepted packet.
5. For a no-position packet, `OrderedPlayerState` retains the last XYZ, but still advances `previous=current`, creates a new current state, observes connection timing, and gives that transition to live analysis.
6. Observed velocity is set to the XYZ difference between the two latest accepted position states. It is not a confirmed internal client velocity and is not normalized for elapsed client ticks.
7. `LiveAnalysisService` evaluates every `MovementObservation`, including observations where `positionChanged=false`. It captures a collision snapshot centered on the reported current position.
8. The collision adapter scans a fixed 5×6×5 block volume from already-loaded chunks. Any unloaded chunk yields `UNAVAILABLE`; any non-empty partial collision shape anywhere in the volume yields `PARTIAL`; only full cubes are represented.
9. The movement environment includes Speed and Jump Boost amplifiers plus Slow Falling/Levitation booleans. It does not include Slowness, movement-speed attributes, step height, pose, sneak state confidence, material slipperiness, fluids, climbables, or block/entity forces. Known input is deliberately omitted, so 72 plausible digital inputs are generated.
10. `Physics_1_21_11` applies one simplified full simulation step to the previous state for every evaluated observation. It uses observed displacement as velocity, fixed full-block collision, fixed ground slipperiness, and no client-tick-duration reconstruction.
11. The legal envelope is the bounding extent of candidates, while residual is the Euclidean distance to the closest candidate position.
12. `MovementPredictionCheck` treats residual ≤0.03 as valid, 0.03–0.10 as suspicious, and >0.10 as invalid. Transition and high-uncertainty snapshots become inconclusive; teleport matches are exempt. Before correction, a single suspicious result generated accumulated evidence.
13. `ConnectionEstimator` derives jitter and burst state from packet arrival intervals, not client simulation time. It adds uncertainty for jitter, bursts, server tick degradation, lifecycle transitions, and unconsumed server velocity.
14. `EvidenceAccumulator` adds a residual-weighted contribution to a decaying per-player/check score. At configured bands it promotes LOW→MEDIUM→HIGH→CRITICAL.
15. `AlertAggregator` filters severity, suppresses duplicates, applies cooldowns, and publishes aggregated alerts. It did not know check maturity, so unreliable movement evidence eventually became normal staff and Discord output.

## State availability at evaluation

| Required state | Current source | Reliability before correction |
|---|---|---|
| Packet type/variant | PacketEvents packet type used only to enter flying-family branch | Exact variant was not retained in `MovementObservation` or replay evidence. |
| Packet thread | PacketEvents callback | Safe ingestion, but no explicit thread identity in evidence. |
| Ordering | Per-session atomic sequence and bounded mailbox | Stable local arrival ordering; not a client-tick model. |
| Previous/current state | Before/after every accepted observation | May represent rotation-only packets, same-tick intermediates, or burst delivery rather than adjacent client simulation ticks. |
| Teleport | Outbound position packet plus confirm/pending queue | Destination fallback can miss relative-flag reconstruction; transition clears on a destination match while history remains pending. |
| Velocity | Outbound entity velocity queue | First following movement marks it consumed; no exact accumulation with other forces. Movement prediction skips while records remain. |
| Input | `PLAYER_INPUT` plus fallback candidates | Input age/tick is absent; sprint/sneak certainty is absent; unavailable input was not itself the main alert guard. |
| Effects | Bukkit snapshot during drain | Speed, Jump Boost, Slow Falling, Levitation only; no Slowness or broader attributes. |
| Attributes | None | Missing movement speed, flying speed, gravity, step height, safe-fall and class modifiers. |
| Collision | Main-thread fixed local scan | Full cubes only; centered on current position; snapshot identity is only server tick; no surrounding block payload in replay. |
| World timestamp | `TickHealthSnapshot.tick` | No block revision or capture time distinct from evaluation. |
| Server tick | Tick health monitor | Present. |
| Estimated client tick | None | Critical missing state. |
| Simulator candidates | 72 input combinations | One simplified physics step; no material/fluid/pose/attribute candidates. |
| Residual | Closest candidate Euclidean position distance | Meaningless when state pair is not one client tick. |
| Uncertainty | Arrival jitter/burst/tick/transition/force score | Does not directly invalidate same-tick duplicates or missing physics state. |
| Alert maturity | None | Experimental results could generate normal output. |

## Root-cause matrix

| Suspected cause | Finding |
|---|---|
| Incorrect packet ordering | Local sequence ordering is correct, but it orders arrival observations—not complete client ticks. |
| States from different ticks | Yes. No client tick estimator or same-server-tick coalescing exists. |
| Arrival time treated as simulation time | Yes for Timer; movement assumes one step per packet regardless of interval. |
| Missing `PLAYER_INPUT` | Yes/partial. Plausible candidates mitigate direction, but input age, analog state, sprint/sneak transitions, and pose remain unknown. |
| Sprint/sneak | Sprint is only candidate input; sneak has no movement reduction or pose semantics. |
| Jump | Simplified impulse and ordering; repeated/no-position observations can incorrectly advance gravity/jump. |
| Gravity/friction/slipperiness | Simplified constants/order and fixed 0.6 slipperiness; block material is ignored. |
| Step height/collision shapes | Missing. Partial shapes make the whole snapshot inconclusive, but transitions into/out of such areas are not modelled. |
| Stale snapshot/chunks | Snapshot is current main-thread data, but it is centered on received rather than last-confirmed state. Unloaded chunks are safely inconclusive. |
| Teleport/velocity/explosion | Teleport and entity velocity are partial; explosion/action composition and exact timing are absent. |
| Effects/attributes | Incomplete. This can directly shrink legal candidates. |
| Class abilities/launch pads | Context only. Typed action registration is not connected to most mechanics. |
| Respawn/world change/correction | Lifecycle guards exist, but only a two-tick stabilization boundary is used and relative correction reconstruction is incomplete. |
| Packet bursts/jitter/lag | Arrival-based uncertainty exists, but movement can still evaluate each packet; Timer can misread sustained delivery patterns. |
| Floating precision | A fixed 0.03 valid band is too small to compensate for model error and does not solve missing state. |
| Packet variants omitting fields | Definite root cause. No-position observations are evaluated as complete movement. |
| On-ground interpretation | Client claim is copied directly; no pose/fluid/shape-aware reconciliation. |
| Duplicate/intermediate evaluation | Definite root cause. Every accepted flying-family packet is evaluated independently. |

## Required corrections

1. Add maturity gates before any further live alerts. Persist experimental evidence but suppress ordinary staff/Discord output.
2. Retain exact movement packet variant and position/rotation presence. Never run spatial prediction for `positionChanged=false`.
3. Establish a last-confirmed position state and a conservative client-step estimate. Coalesce or mark same-server-tick/intermediate observations inconclusive; never blindly advance physics once per arrival.
4. Expand trace frames with packet, timing, pose, effect, attribute, collision, surrounding-block, teleport/velocity, class, and trusted-action context.
5. Replace “known enough” defaults with capability checks. Missing pose, attribute, material, collision, timing, or typed ability state must return `INCONCLUSIVE`.
6. Build legitimate traces independently from check thresholds. No movement check can be `SHADOW_VALIDATED` until the relevant categories pass and live ordinary movement stops accumulating meaningful evidence.
7. Keep movement prediction unified; add evidence modules only after the reconstructed candidate set is credible.

## Safety status

The engine remains SHADOW-only. Punishments, setbacks, kicks, bans, and command dispatch remain disabled. Until trace gates pass, all current checks are `EXPERIMENTAL`, evidence logging is diagnostic only, and normal staff/Discord alerts are disabled by default.
