# Annihilation Trusted Actions

The game plugin remains authoritative for actions it creates. It publishes
typed, player-specific, bounded actions through `AnticheatIntegration`; the
bridge never infers permanent safety from a selected class.

## Family mapping

### Movement (`Simulation`)

Suppress while an applicable active action exists:

- `TeleportRequest`
- `VelocityRequest`
- `MovementModifierRequest`
- a `MOVEMENT_PREDICTION` `AbilityWindowRequest`
- collision changes that make the player's current client movement uncertain

This covers accepted plugin teleports and velocities used by Scout, Acrobat,
Assassin, Dasher, Scorpio, Swapper, Transporter, pads, knockback, explosions,
respawns, boss travel, Spider motion, and vehicles when those mechanics
publish through the shared Bukkit events or typed API.

Generic teleport and velocity observations are intentionally short. Ongoing
mechanics must refresh a narrow typed action at their mutation site.

### Combat (`Reach`)

Suppress only for a relevant `CombatModifierRequest`. Projectile, potion,
effect, reflected, and server-generated kit damage do not create a Grim
client-attack flag and are never reclassified as Reach by this bridge.

### Mining (`FastBreak`)

Suppress only for an active `MiningModifierRequest` or exact
`BlockInteractionModifierRequest` created for that player. Infinite resource
replacement currently publishes a two-second exact-coordinate modifier.

GrimAPI 1.2.4 does not expose the target block coordinate on `FlagEvent`.
Consequently the bridge can verify that the game registered a current
player-specific mining action, but cannot compare that action's coordinate
with Grim's private target coordinate. This conservative limitation must be
validated live and remains documented rather than widened into a class
exemption.

## Lifecycle

- Actions expire in both monotonic time and server ticks.
- A player has a bounded maximum of active actions.
- Quit/disable clears actions and context.
- Selection alone never creates an exemption.
- Suppressed flags increment diagnostics but are not stored as accepted
  detections or sent to staff/Discord.
