# Performance

Measurements were taken on 15 July 2026 with Eclipse Temurin 21.0.11 on an AMD Ryzen 5 3600. They are synthetic micro-probes, not a production or match-load claim. Run `gradlew.bat :anticheat-testkit:performanceProbe` to repeat them.

| Probe | Operations | Mean time | Approximate allocation |
|---|---:|---:|---:|
| Narrow deterministic simulation | 500,000 | 116.94 ns/op | 144.00 bytes/op |
| Ordered state reduction with transition snapshots | 500,000 | 977.90 ns/op | 949.12 bytes/op |
| Historical reach, one plausible victim | 200,000 | 233.84 ns/op | not measured |
| Legal mining start/finish cycle | 200,000 | 685.85 ns/cycle | not measured |

Run the correction probes with `gradlew.bat :anticheat-testkit:correctionPerformanceProbe`.

Packet callbacks remain bounded, do not use Bukkit world APIs, do not touch disk/network, and never wait on Discord. Main-thread draining is capped by `maximum-drain-per-tick`. Collision snapshots inspect a fixed 5×6×5 area of already-loaded blocks and reject partial/unavailable geometry. Replays retain 96 frames per active player. Evidence, notification, and disk-writer queues have hard capacities; overload drops optional work/old notifications and exposes counters through `/ac health`.

The single asynchronous storage writer uses atomic replace and retention cleanup. The localhost feed uses one daemon executor and rate-limits returned notifications. Neither is in the gameplay decision path.

`/ac health` now reports live average time for movement, collision capture, reach, mining, combat history, evidence, and alert generation. Still required before any production-readiness claim: p50/p95/p99 at expected population, Bukkit ray/collision allocation, storage throughput/growth, queue depth during packet floods and Discord outage, garbage collection, and a multi-hour movement-heavy match soak. The safety target remains under 1 ms/tick at 100 tracked players, but this has not been demonstrated.
