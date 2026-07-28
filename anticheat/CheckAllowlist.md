# Check Allowlist

## Pinned engine

- GrimAC `2.3.73`, stable Bukkit release, published 9 March 2026.
- Official artifact:
  `https://cdn.modrinth.com/data/LJNGWSvH/versions/1FIGlM6Q/grimac-bukkit-2.3.73.jar`
- SHA-256:
  `a095331a8ba47286b27bdb9b51f0d35ae4a227632a2c50b25cedba85439f1810`
- Official source tag:
  `https://github.com/GrimAnticheat/Grim/tree/v2.3.73`
- Source commit: `879d566c05bc6b03918c5f24bb5da1a209352b99`

The stable artifact embeds GrimAPI `1.2.4.0` and a shaded PacketEvents
`2.11.2+675bc5c-SNAPSHOT`. Its generated `plugin.yml` has no PacketEvents
dependency. A separate PacketEvents plugin must therefore not be installed
for this deployment.

## Forwarded checks and action policy

| Exact Grim name | Family | Action | Reason |
|---|---|---|---|
| `Simulation` | Movement | Report only | Grim's compensated movement prediction is the narrow initial signal for impossible speed/flight movement. Movement flags remain cancelled and cannot modify packets or setback players. |
| `Reach` | Combat | Prevent and report | Grim reconstructs compensated entity positions and the current interaction-range rules. Its `block-impossible-hits` path cancels attacks known to be impossible. |
| `FastBreak` | Mining | Prevent and report | Grim tracks client digging order and compensated block/tool state, then cancels a digging action after its conservative accumulated timing buffer flags. |

Matching is exact and case-insensitive after trimming. Prefix, substring, and
display-name matching are prohibited.

## Pinned prevention source audit

Reviewed 24 July 2026 against source commit
`879d566c05bc6b03918c5f24bb5da1a209352b99`:

- [`Reach.java`](https://github.com/GrimAnticheat/Grim/blob/v2.3.73/common/src/main/java/ac/grim/grimac/checks/impl/combat/Reach.java)
  cancels known-impossible interaction packets when packet modification and
  `Reach.block-impossible-hits` are enabled. Its source explicitly notes that
  packet ordering can allow borderline 3.00–3.03-block hits.
- [`FastBreak.java`](https://github.com/GrimAnticheat/Grim/blob/v2.3.73/common/src/main/java/ac/grim/grimac/checks/impl/breaking/FastBreak.java)
  cancels the digging action only after the accumulated break-time or
  inter-break-delay advantage exceeds 1000 ms.
- [`Check.java`](https://github.com/GrimAnticheat/Grim/blob/v2.3.73/common/src/main/java/ac/grim/grimac/checks/Check.java)
  shows that cancelling `FlagEvent` makes `flagAndAlert` return false. Reach and
  FastBreak flags therefore have to complete for their native cancellation path
  to run.
- [`PunishmentManager.java`](https://github.com/GrimAnticheat/Grim/blob/v2.3.73/common/src/main/java/ac/grim/grimac/manager/PunishmentManager.java)
  exposes every configured alert, log, webhook, proxy action, and arbitrary
  command through cancellable `CommandExecuteEvent`. The bridge cancels all of
  those events.

## Explicitly excluded

`NoFall`, `GroundSpoof`, `Phase`, `NoSlow`, `Timer`, `TimerLimit`,
`TickTimer`, `VehicleTimer`, `AntiKB`, `AntiKnockback`, `AntiExplosion`,
`Hitboxes`, placement, packet-order, inventory, aim, exploit, and every other
check are not forwarded in this milestone.

They may still execute inside an unmodified Grim installation. The bridge
cancels their flags and denies their per-check packet modification permission;
only the three allowlisted names become project evidence.

## Prevention boundary

This milestone authorizes action cancellation only for exact Reach and
FastBreak. It does not authorize punishment. Every Grim command event and every
setback remains cancelled. Expanding prevention or changing the allowlist
requires:

1. source review against the pinned Grim version;
2. automated mapping/filter coverage;
3. legitimate and invalid private-server traces;
4. false-positive review for Annihilation mechanics; and
5. a documented configuration and deployment change.
