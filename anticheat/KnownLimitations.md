# Known Limitations

This is a detection-only observation build. It is not calibrated for automatic
punishment, and no automatic punishment exists in the project.

## Detection limits

- Only Grim's exact `Simulation`, `Reach`, and `FastBreak` flags are retained.
  NoFall, timer, velocity, phase, hitbox, packet, inventory, placement, and all
  other families are intentionally ignored.
- The bridge deliberately trusts Grim's compensated state rather than exposing
  unstable internal prediction classes. A pinned Grim upgrade therefore
  requires source/API review and the full live matrix.
- Grim verbose text is useful supporting context, not a standalone proof of
  cheating.
- Evidence scores and alert thresholds have automated coverage but have not yet
  been tuned from a high-population Annihilation match.
- The Discord movement gate currently requires decaying evidence score 16. This
  is a conservative provisional default chosen to suppress isolated natural
  movement observations; the legitimate and invalid private-server matrix must
  be completed before treating it as calibrated.

## Game-integration limits

- Existing game integration publishes broad lifecycle context plus exact
  teleport, velocity, and resource-regeneration actions. Movement-heavy class
  abilities still require one-by-one private trace confirmation.
- Suppression is intentionally conservative and can reduce coverage during an
  active trusted action.
- A class name alone never exempts a player. Any unregistered custom mechanic
  may therefore create observation noise until an exact typed action is added.

## Operational limits

- Retained in-memory evidence resets on restart. Individual JSON records persist
  until retention cleanup.
- Bounded queues drop newest work under overload and expose counters in
  `/ac health`; evidence cannot be guaranteed after a reported drop.
- The Discord feed is loopback-only and its outbox is memory-backed. Discord
  outages cannot block Paper, but a long outage can overflow the notification
  queue while local evidence continues.
- Discord delivery is at-least-once around bot restarts, so rare duplicate
  embeds are possible.
- Folia, proxies with protocol translation, Geyser/Bedrock, and non-native
  1.21.11 clients are not validated.
- No real cheat-client sessions, multi-hour population soak, severe-lag matrix,
  or production Discord outage drill has been completed in this environment.

The exact incomplete scenarios are tracked in
[TestingMatrix.md](TestingMatrix.md). Passing unit tests and a clean Paper boot
must not be described as live cheat validation.
