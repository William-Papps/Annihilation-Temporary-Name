# Threat Model

## Assets and security goals

Protect match integrity, player trust, server availability, evidence confidentiality, and administrative control. The system should identify mechanically impossible behavior without punishing legitimate latency, lag, version behavior, or Annihilation abilities.

## Trust boundaries

- Every client packet and packet field is untrusted.
- PacketEvents supplies decoded transport data but does not make it truthful.
- Paper events describe server decisions but can be changed or cancelled by other plugins.
- AnnihilationPlugin is trusted only through authenticated in-process API calls; submitted values are validated and bounded.
- Configuration and staff commands are privileged input and require validation/rate limits.
- Stored replays/evidence are sensitive operational data, not public telemetry.

## Adversaries and capabilities

An attacker can alter movement inputs, packet cadence/order, ground flags, rotations, attacks, interactions, inventory actions, and packet values; delay, burst, omit, duplicate, or malformed-send packets; probe visible enforcement; exploit ability windows; intentionally enter uncertain collision/chunk states; reconnect; coordinate with another player; and induce resource pressure.

The model also covers accidental faults: ordinary packet loss, proxy translation, server stalls, chunk loads, plugin races, cancelled teleports, stale snapshots, and legitimate accessibility input.

## Required controls

- Reject or safely ignore NaN, infinity, non-finite rotations/vectors, impossible world coordinates, and invalid enum/state representations before simulation.
- Preserve per-connection order with monotonic sequence numbers and bounded mailboxes.
- Never call unsafe Bukkit world APIs from packet threads.
- Bind every trusted action to UUID, type, source plugin, start, expiry, value bounds, and a revocable token.
- Reject generic or indefinite exemptions; cap durations and quantities at the API boundary.
- Treat missing/stale collision, overflow, transition state, and high uncertainty as `INCONCLUSIVE`.
- Keep evidence structured and size-bounded; never log IP addresses or raw untrusted binary payloads.
- Rate-limit alerts, debug capture, replay recording, administrative queries, setbacks, and disk writes.
- Keep bans absent/disabled. One packet cannot escalate enforcement.

## Abuse cases

| Abuse | Control |
|---|---|
| Submit a long ability window then cheat | Typed maximum duration, narrow affected domains, source/reason audit, automatic expiry, and evidence retaining the modifier. |
| Reuse stale teleport/velocity | Sequence-bound one-shot consumption and short protocol-aware expiry. |
| Flood movement packets | Bounded queue, cadence evidence, safe dropping into degraded/inconclusive mode, connection-level rate metric. |
| Hide in unloaded chunks | No speculative chunk loads; collision unavailable means inconclusive plus operational diagnostic. |
| Leak thresholds through commands | Permission checks, concise staff output, no normal-user check details. |
| Poison replay/log storage | Length limits, sanitized records, UUIDs only, atomic files, retention limits, no binary echo. |
| Destabilize server through anticheat load | Bounded history/executors, no listener I/O, performance counters, overload circuit breaker. |
| False report from plugin teleport cancellation | Trusted action has `PENDING/APPLIED/CANCELLED`; paper adapter reconciles actual outcome. |
| Cross-world or respawn stale state | Epoch increment clears incompatible histories and forces transition uncertainty. |

## Non-goals for milestone one

Automatic punishment, subjective aim classification, broad multi-version support, Folia, Bedrock/Geyser, proxy-side enforcement, complete vanilla physics, reach enforcement, combat enforcement, and attempts to detect every cheat family.

## Privacy

Evidence contains UUID, check/state data, tick/time, world key and position. It contains no IP address, chat, account token, or external telemetry. Replay recording is off by default. Retention and deletion tooling are later rollout work; milestone fixtures are synthetic and contain no player data.
