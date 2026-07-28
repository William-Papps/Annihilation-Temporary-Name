# Paper 1.21.11 Physics Definitions

This file records the provenance of every constant currently used by `Physics_1_21_11`. They are code-owned, version-labelled, and deliberately absent from YAML. The implementation was checked against the mapped Paper 1.21.11 runtime at `versions/1.21.11/paper-1.21.11.jar` using `javap -c -p`; that jar is the locally installed Paper transformation of the Mojang server. Native-client trace validation is still required because server `LivingEntity` movement is a derivation source, not proof of every client edge case.

| Constant | Value | Unit / derivation | 1.21.11 runtime source | Test / tolerance |
|---|---:|---|---|---|
| gravity | `0.08` | blocks/tick²; default `gravity` attribute | `Attributes` default and `LivingEntity.travelInAir -> getEffectiveGravity` | `Physics_1_21_11Test.observedAirDisplacementUsesAirAndVerticalDragOrdering`; `1e-12` arithmetic tolerance |
| vertical drag | `0.98` | multiplier applied after effective gravity | `LivingEntity.travelInAir` | same test; `1e-12` |
| air horizontal drag | `0.91` | multiplier/tick | `LivingEntity.travelInAir` | same test; `1e-12` |
| ordinary block friction | `0.6` | vanilla default block friction | `Block` default transformed runtime behavior; non-default/special blocks are rejected by `PaperCollisionSnapshot` | ground reconstruction test; `1e-12` |
| ordinary ground acceleration | `0.1` | blocks/tick²; `movement_speed * 0.21600002 / friction³`, with player movement speed `0.1` and friction `0.6` | `Player.createAttributes` and `LivingEntity.getFrictionInfluencedSpeed` | deterministic ground sprint test; `1e-12` |
| air acceleration | `0.02` | blocks/tick²; player `getFlyingSpeed` while not sprinting | `Player.getFlyingSpeed` | exercised by deterministic candidate tests; live trace gate remains open |
| sprint multiplier | `1.3` | movement-speed multiplier; sprint modifier adds `0.3` multiplied total | `LivingEntity.SPEED_MODIFIER_SPRINTING` | deterministic ground sprint expected displacement `0.13`; `1e-12` |
| jump impulse | `0.42` | blocks/tick; player jump-strength attribute | `Attributes.JUMP_STRENGTH`, consumed by `LivingEntity.getJumpPower` | jump candidate unit coverage; live trace gate remains open |
| player half width / height | `0.3 / 1.8` | blocks; ordinary standing collision envelope | standing Paper player dimensions; runtime capture rejects non-standing pose | collision fixture tests; numerical boundary epsilon `1e-9` |

Paper exposes movement, gravity, step-height, reach, and mining attributes. The adapter requires ordinary default movement/gravity/step-height attributes before using this narrow simulator. Special friction, partial shapes, fluids, climbables, crawling, swimming, gliding, vehicles, effects, or class actions are `INCONCLUSIVE`, never compared to these constants.

The mining engine does not duplicate hardness/tool/effect formulas. Paper 1.21.11 `Block#getBreakSpeed(Player)` returns progress per tick and accounts for tools, enchantments, potion effects, water, and other current player state. The engine reaches legal completion at accumulated progress `1.0`, with one server-tick tolerance solely for start-tick accounting. Reach uses the live `ENTITY_INTERACTION_RANGE` attribute; mining range uses `BLOCK_INTERACTION_RANGE`.

Primary references:

- [Paper 1.21.11 Block API](https://jd.papermc.io/paper/1.21.11/org/bukkit/block/Block.html)
- [Paper 1.21.11 Attribute API](https://jd.papermc.io/paper/1.21.11/org/bukkit/attribute/Attribute.html)
- [PacketEvents source](https://github.com/retrooper/packetevents)
