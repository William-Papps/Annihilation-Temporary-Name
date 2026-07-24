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

## Forwarded checks

| Exact Grim name | Family | Initial status | Reason |
|---|---|---|---|
| `Simulation` | Movement | Observe | Grim's compensated movement prediction is the narrow initial signal for impossible speed/flight movement. |
| `Reach` | Combat | Observe | Grim reconstructs compensated entity positions and the current interaction-range rules. |
| `FastBreak` | Mining | Observe | Grim tracks client digging order and compensated block/tool state. |

Matching is exact and case-insensitive after trimming. Prefix, substring, and
display-name matching are prohibited.

## Explicitly excluded

`NoFall`, `GroundSpoof`, `Phase`, `NoSlow`, `Timer`, `TimerLimit`,
`TickTimer`, `VehicleTimer`, `AntiKB`, `AntiKnockback`, `AntiExplosion`,
`Hitboxes`, placement, packet-order, inventory, aim, exploit, and every other
check are not forwarded in this milestone.

They may still execute inside an unmodified Grim installation. The bridge
cancels every Grim flag and applies the global no-setback/no-packet-modification
permissions, but only the three allowlisted names become project evidence.

## Promotion rule

No check is enforcement eligible. Changing an allowlist entry requires:

1. source review against the pinned Grim version;
2. automated mapping/filter coverage;
3. legitimate and invalid private-server traces;
4. false-positive review for Annihilation mechanics; and
5. a documented configuration and deployment change.
