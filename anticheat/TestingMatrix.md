# Testing Matrix

## Results recorded 24 July 2026

- Full anticheat `clean build`: passed with `-Xlint:all` and `-Werror`.
- Bridge tests: 18 passed across 10 suites; 0 failed, errored, or skipped.
- Full Annihilation plugin `clean build`: passed.
- Discord bot: 9 tests passed after a clean `npm ci`; dependency audit reported
  zero vulnerabilities.
- Official Grim artifact: SHA-256 matched the deployment manifest and its
  embedded `plugin.yml` identified GrimAC 2.3.73.
- Isolated Paper 1.21.11 smoke server: GrimAC, bridge, and game plugin all
  enabled; `/plugins`, `/ac status`, and `/ac health` executed; shutdown exit
  code was 0.
- Real-player legitimate and invalid sessions below: not performed.

The smoke test proves installation/startup only. It does not satisfy cheat
detection or false-positive calibration acceptance criteria.

## Automated

- Exact allowlist and unrelated-check rejection
- Async flag cancellation and bounded ingestion
- Trusted-action applicability and expiry
- Per-player suppression isolation
- Evidence accumulation and shared event IDs
- Staff/Discord deduplication and rate limits
- Sustained notification grouping while raw evidence remains independent
- Discord MEDIUM severity filtering and movement score gating
- Local evidence persistence and queue overflow
- Feed authentication, missing secrets, and health output
- Configuration validation and reload
- Global no-setback, per-check packet-modification permissions, and total Grim
  command cancellation
- Exact Reach/FastBreak prevention policy and pinned config-name exceptions
- Discord bot parsing, compact plain-language formatting, cursor handling, and
  outage retry

## Private Paper server: legitimate

- Walk, sprint, jump, swim, climb, crawl, and ordinary falling
- Slabs, stairs, trapdoors, fences, ice, slime, honey, soul sand, cobwebs
- Knockback, explosions, low TPS, and high latency
- Scout, Acrobat, Assassin, Dasher, Scorpio, Swapper, Transporter, Spider
- Launch/jump pads, teleports, death, respawn, world changes, boss portals
- Robin Hood horses and other supported vehicles
- Normal melee at legal range and changed interaction-range attributes
- Every tool tier, Efficiency, Haste, Mining Fatigue, water, airborne mining
- Infinite resources, class tools, protected blocks, and Nexus interaction

## Private Paper server: invalid

- Obvious sustained speed
- Sustained unauthorised flight and impossible vertical movement
- Melee attacks clearly beyond legal range
- Clearly impossible or accelerated block breaking

For invalid Reach and FastBreak, acceptance now requires both a matching local
evidence record and cancellation of the invalid hit/digging action. Record the
first FastBreak action at which Grim's documented 1000 ms buffer begins
cancelling. For Reach, separately record borderline 3.00–3.03 and clearly
impossible distance cases.

## Acceptance evidence

Each accepted scenario records:

- server and plugin versions;
- client version and controlled latency/TPS;
- expected result;
- local evidence ID;
- matching in-game and Discord event IDs where an alert is expected; and
- false-positive/suppression notes.

Automated tests cannot satisfy this live matrix. Until these sessions are
recorded, the bridge is an uncalibrated prevent-and-report build, not complete
cheat prevention or a punishment-ready anticheat.
