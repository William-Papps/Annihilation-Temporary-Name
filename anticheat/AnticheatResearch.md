# Anticheat Research

Research date: 15 July 2026. Target: Paper 1.21.11, Java 21, Java Edition clients using the native 1.21.11 protocol. This is a feasibility record, not a claim of production readiness.

## Evidence labels

- **CONFIRMED-API**: guaranteed by the cited Paper or PacketEvents API for the pinned line.
- **CONFIRMED-PROTOCOL**: represented by the 1.21.11 packet schema/wrapper and must still be capture-tested against the deployed build.
- **CONFIRMED-VANILLA**: derived from the exact 1.21.11 game implementation or generated data and covered by a deterministic test.
- **ASSUMPTION**: conservative engineering model awaiting a stronger source.
- **CAPTURE**: requires client/server packet captures.
- **LIVE**: requires real clients under latency, loss, server stalls, and plugin interactions.

## Platform findings

| Area | Finding | Status | Consequence |
|---|---|---|---|
| Paper version | Paper versions 1.20 through 1.21.11 use Java 21. The supported compile coordinate is `io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT`. | CONFIRMED-API | Compile and test with a Java 21 toolchain; do not use newer Java APIs. |
| Thread safety | Paper states that world-state APIs are generally unsafe asynchronously. | CONFIRMED-API | Packet listeners create immutable input snapshots only. World/collision snapshots are captured on the owning server thread. |
| Teleports | Paper exposes sync and async teleports and warns against blocking on `teleportAsync`. | CONFIRMED-API | Trusted teleports are registered before dispatch and reconciled with outbound position plus inbound confirm. No future joins on the tick thread. |
| Scheduling | Twenty server ticks are not guaranteed to equal one second under lag. | CONFIRMED-API | Evidence records server tick and monotonic time. Tick health is uncertainty, never proof. |
| Ping | `Player#getPing()` is a weighted application-layer estimate and Paper explicitly says not to use it for anticheat decisions. | CONFIRMED-API | It is only a qualitative signal. Packet acknowledgement timing and jitter are tracked separately. |
| Folia | Folia has parallel region tick loops and requires entity/region schedulers and ownership-aware access. | CONFIRMED-API | Milestone one deliberately reports Folia unsupported and does not set `folia-supported`. The core remains platform-neutral for a later region adapter. |

Sources: [Paper project setup](https://docs.papermc.io/paper/dev/project-setup/), [Paper 1.21.11 requirements](https://docs.papermc.io/paper/getting-started/), [Paper scheduling](https://docs.papermc.io/paper/dev/scheduler/), [Paper teleportation](https://docs.papermc.io/paper/dev/entity-teleport/), [Paper `Player#getPing()`](https://jd.papermc.io/paper/1.21.11/org/bukkit/entity/Player.html#getPing()), [Paper/Folia support](https://docs.papermc.io/paper/dev/folia-support/), [Folia design](https://github.com/PaperMC/Folia).

## Packet layer

PacketEvents 2.13.0 is the selected packet abstraction. Its maintained `spigot` module documents Paper and Folia as supported platforms. It exposes platform-neutral users and wrappers for movement and teleport confirmation. It is installed as a separate required plugin and is `compileOnly`; it is not shaded.

The first ingest set is intentionally small:

- inbound movement position, look, position-and-look, and status-only movement packets;
- inbound 1.21.11 player-input changes (forward/back/left/right/jump/shift/sprint);
- inbound teleport confirmation;
- outbound server position/correction packets;
- outbound entity/player velocity packets where the tracked player is the target;
- join, respawn, world change, death, and disconnect lifecycle events from Paper;
- trusted actions submitted through the public API before the game plugin applies them.

Ordering is connection-local. Every accepted packet receives a monotonically increasing sequence at the listener. A bounded single-consumer mailbox per player publishes immutable snapshots to checks. A packet thread never reads Bukkit world state.

PacketEvents wrappers confirm that teleport confirmations carry the server teleport identifier. For 1.21.11, PacketEvents also confirms that `PLAYER_INPUT` carries all movement input booleans when they change. The simulator uses the last ordered input; it enumerates plausible inputs only when input is missing or uncertain. The public protocol descriptions and PacketEvents schema confirm the position/rotation and confirmation exchange, but exact ordering around respawn, cross-world teleport, duplicate confirmations, proxy translation, velocity, and plugin cancellation is marked CAPTURE.

Sources: [PacketEvents development setup](https://docs.packetevents.com/introduction/development-setup/), [PacketEvents listener documentation](https://docs.packetevents.com/processing-and-sending/introduction-to-packet-listeners/), [PacketEvents 2.13.0 player-input wrapper](https://javadocs.packetevents.com/com/github/retrooper/packetevents/wrapper/play/client/WrapperPlayClientPlayerInput.html), [PacketEvents 2.13.0 teleport-confirm wrapper](https://javadocs.packetevents.com/com/github/retrooper/packetevents/wrapper/play/client/WrapperPlayClientTeleportConfirm.html), [PacketEvents repository](https://github.com/retrooper/packetevents), [Prismarine 1.21.11 protocol implementation](https://github.com/PrismarineJS/node-minecraft-protocol), [Minecraft protocol login sequence](https://minecraft.wiki/w/Minecraft_Wiki:Projects/wiki.vg_merge/Protocol_FAQ).

## Prediction architecture findings

Grim was examined only as an architectural reference. Its public design demonstrates why a serious predictor needs per-player world replication, latency-compensated state, input enumeration, version-specific collision, and ordered packet processing. No Grim source code, constants, names, or implementation text is copied.

The milestone simulator is deliberately narrower than Grim:

- exact target is only 1.21.11;
- supported initial mode is ordinary ground/air walking, sprinting and jumping over known full-block collision;
- plausible inputs are enumerated instead of assuming a single input;
- server velocity, trusted movement modifiers, and acknowledged teleports are explicit branches;
- missing collision, chunk transition, vehicle, fluid, climbable, piston, elytra, or uncertain tick state returns `INCONCLUSIVE`;
- one residual is never punishment evidence.

Sources: [Grim repository and architecture overview](https://github.com/GrimAnticheat/Grim), [Grim GPL-3.0 license](https://github.com/GrimAnticheat/Grim/blob/2.0/LICENSE).

## Vanilla physics and collision

Minecraft does not publish a normative prose movement specification. The authoritative implementation is the exact game version, subject to the Minecraft EULA. Paper's supported development route for server internals is paperweight-userdev; redistributing the server jar is not permitted. Community data sets can help cross-check collision shapes, but they are not sufficient proof of client movement order.

For milestone one:

- constants in `Physics_1_21_11` are isolated and version-labelled;
- each constant has provenance notes and deterministic tests;
- basic gravity, vertical drag, ground/air acceleration, sprint multiplier, jump impulse, and block slipperiness are treated as ASSUMPTION until verified against decompiled 1.21.11 under the applicable EULA and packet captures;
- full-block AABBs are supported;
- partial shapes, fluids, climbables, honey, slime, powder snow, bubble columns, step order, entity collision, moving pistons, vehicles, crawling, swimming, and elytra are explicitly unsupported and produce `INCONCLUSIVE`;
- unloaded or stale collision snapshots never default to air or solid.

Sources: [Paper paperweight-userdev](https://docs.papermc.io/paper/dev/userdev/), [Minecraft Java server/EULA notice](https://www.minecraft.net/en-us/download/server), [Minecraft EULA](https://www.minecraft.net/en-us/eula), [Prismarine minecraft-data](https://github.com/PrismarineJS/minecraft-data), [Prismarine data generator](https://github.com/PrismarineJS/minecraft-data-generator).

## Teleport, velocity, acknowledgements, and uncertainty

Teleport acceptance is a state transition, not a distance exemption. A pending teleport has an identifier when observed at packet level, destination envelope, creation sequence/tick, expiry, source, and acknowledgement state. Movement matching a pending teleport is reconciled; unrelated movement is still evaluated. Expiry or an unknown confirmation raises diagnostic evidence but not punishment.

Velocity is a queued external force with vector, source, application tick/sequence, expiry, and consumption state. The predictor includes applicable force branches. It does not demand an exact response during uncertain delivery windows. Plugin-issued forces should be submitted through the API before `setVelocity`.

Connection uncertainty combines acknowledgement RTT samples, robust jitter, packet inter-arrival variance, recent burst/backlog, lifecycle transitions, pending teleport/velocity ambiguity, and server tick health. It is a structured value with reasons. Paper ping is informational only. High uncertainty widens the set of outcomes and can force `INCONCLUSIVE`; it does not merely add an arbitrary distance allowance.

## Combat, reach, and interactions

Reach and interaction checks are research-only in milestone one. Correct validation requires attacker and target histories, eye and bounding-box state, attack sequence, client/server interpolation assumptions, latency uncertainty, entity visibility, custom damage/projectiles, and Annihilation abilities. No naive point-to-point limit is implemented.

Future deterministic invariants with lower ambiguity include non-finite packet values, impossible protocol ordering, invalid entity identifiers, invalid inventory state identifiers, and impossible dig/placement transitions. Even those require cancellation and plugin-state reconciliation before enforcement.

## Tick model

`TickHealthMonitor` samples monotonic time at the tick boundary and publishes immutable health: tick number, last/rolling duration, scheduling delay, bounded ingest backlog, and degradation level. Planned thresholds are operational safety controls, not cheat thresholds. When overloaded, optional analysis is skipped and results become `INCONCLUSIVE`.

## Licence audit

| Codebase/data | Licence found | How used |
|---|---|---|
| Paper | GPL-3.0 inherited overall, with identified contributors optionally licensing their contributions under MIT | Compile-only API and documentation. No server code copied or redistributed. |
| PacketEvents | GPL-3.0 | External required runtime plugin and compile-only API. Not shaded or copied. Distribution/licensing must be reviewed before publishing binaries. |
| GrimAC 2.x | GPL-3.0 | Architectural study only. No code or constants copied. |
| Folia | GPL-3.0 for repository with patch licensing detail | Design study only; unsupported at milestone one. |
| Prismarine minecraft-data / generator | MIT, with upstream-data caveat in minecraft-data | Research cross-check only; no data copied into the milestone. |
| node-minecraft-protocol | BSD-3-Clause | Protocol cross-check only; no code copied. |
| Minecraft server/client | Mojang/Microsoft EULA, not an open-source licence | May be inspected under applicable terms for interoperability; never redistributed. |
| JUnit Jupiter | Eclipse Public License 2.0 | Test-only dependency. |

The new repository does not select or grant a licence on the owner's behalf. Before public distribution, obtain legal review of the PacketEvents runtime-linking model and add an explicit project licence.

## Verification backlog

CAPTURE: native 1.21.11 movement cadence; all teleport variants and confirm ordering; velocity delivery/response; respawn/world-change boundaries; block update latency; transaction/ack suitability; packet bursts and loss; proxy/ViaVersion behavior.

LIVE: high/variable latency and loss; server stalls; chunk load; all partial collision types; effects/attributes; launch pads; every Annihilation movement/combat class; vehicles; elytra; water/lava; pistons; explosions; staff teleports. Until these pass, the system remains shadow-mode engineering software and must not ban.
