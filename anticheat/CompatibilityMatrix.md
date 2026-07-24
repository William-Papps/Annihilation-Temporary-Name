# Compatibility Matrix

## Runtime support

| Environment | Milestone-one status | Notes |
|---|---|---|
| Paper 1.21.11, Java 21, native Java client 1.21.11 | Build target | Requires PacketEvents 2.13.0 as separate plugin. Live verification outstanding. |
| Paper 1.21.11 behind Velocity/Bungee | Research | Proxy ordering/translation capture required. |
| ViaVersion or non-native client | Unsupported | Protocol/physics version translation is not modelled. Results must be inconclusive/excluded from prediction. |
| Folia 1.21.11 | Unsupported | Region ownership adapter and cross-region tests do not exist. |
| Spigot/Purpur | Unsupported | Paper APIs and exact behavior are the contract. |
| Geyser/Bedrock | Unsupported | Different input/protocol behavior; no punishment. |
| Offline mode | Not security-tested | UUID/trust implications need deployment review. |

## Feature support

| Feature | State | Detection behavior |
|---|---|---|
| Ordered movement packet ingestion | Milestone one | Bounded per-player sequence/epoch. |
| Teleport registration and acknowledgement | Milestone one | Pending typed transition; uncertain/expired paths do not punish. |
| Server/plugin velocity | Milestone one | Queued typed external force; exact live response capture pending. |
| Ground/air walk, sprint, jump on known full blocks | Narrow milestone-one support | Deterministic candidate envelope. Physics constants still need capture/source confirmation before enforcement. |
| Missing/stale collision | Supported safety behavior | `INCONCLUSIVE`. |
| Full block AABB | Milestone one test model | Paper snapshot adapter begins conservatively. |
| Slabs/stairs/fences/walls/doors/trapdoors/beds/scaffolding/snow | Research | `INCONCLUSIVE`. |
| Fluids, bubble columns, water/lava movement | Research | `INCONCLUSIVE`. |
| Honey/slime/ice/soul sand/cobweb/powder snow | Research | `INCONCLUSIVE`. |
| Climbing/crawling/swimming/gliding/flying | Research | Typed ability state may explain it; prediction otherwise inconclusive. |
| Pistons/explosions/entity collision/vehicles | Research | Require trusted force/transition and capture; otherwise inconclusive. |
| Timer/cadence | State metrics only | No flag/check in milestone one. |
| Reach/combat/rotation | Research only | No flag/check in milestone one. |
| Inventory/dig/place validation | Research only | Input is not enforced. |
| Setback/kick/ban | Disabled/not implemented | Evidence only. |

## Required deployment compatibility tests

Paper boot with PacketEvents; join/quit/rejoin; position/look variants; teleport/world/respawn confirm; velocity/knockback; high and variable latency; packet loss/bursts; server stalls; chunk transitions; unloaded collision; all potion/attribute changes; every class row in `AnnihilationCompatibilityAudit.md`; launch/jump pads; boss portals; spectator/lobby transitions; administrator teleports.
