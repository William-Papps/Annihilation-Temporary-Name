# Tracked server configuration

The coding-agent installation workflow deploys the files in this directory
alongside verified project plugins. These files are the shared source of truth
for third-party plugin behavior; editing a generated file under the live
server's `plugins/` directory will be overwritten by the next verified
installation. Ordinary `start.bat` runs validate installed runtime files but
never deploy or rebuild them.

## Multiplayer server icon

`server-icon.png` is the canonical 64-by-64 PNG displayed beside the server in
Minecraft's multiplayer menu. Installation validates its PNG header and exact
dimensions before atomically copying it to the Paper server root; startup
quickly revalidates the installed copy. This keeps
local and hosted/manual builds on the same visual identity.

## OldCombatMechanics

The supplied `OldCombatMechanics/config.yml` enables the `old` modeset by
default and restores pre-1.9 attack cooldown, sweep, tool damage, sword
blocking, knockback, regeneration, armor, potion, critical-hit, golden-apple,
fishing-rod, projectile, burning, and ender-pearl behavior configured by the
project owner.

The repository does not track the third-party JAR. The launcher downloads
OldCombatMechanics 2.5.1 from its official Paper Hangar project and verifies
SHA-256 before deployment. Automatic OCM self-updates are disabled so the
running binary remains the reviewed Paper 1.21.11 build.

## KnockbackSync

`KnockbackSync/config.yml` enables latency-aware vertical knockback
synchronization for direct player melee. OldCombatMechanics still owns the base
pre-1.9 knockback vector; KnockbackSync compensates when network delay leaves
the victim grounded on their client but airborne on the server. Off-ground
synchronization is enabled, the player tracking interval stays at Paper's
normal value of two ticks, and self-updates are disabled.

The launcher downloads the official full Bukkit 1.3.6-dev-b141 artifact from
Modrinth and verifies SHA-256 before deployment. That upstream alpha explicitly
lists Paper 1.21.11 and contains a relocated PacketEvents runtime, so no
standalone PacketEvents JAR is required. Its ground, air-combo, varied-ping, and
class-velocity interactions still require a two-player live test before the
combat profile is considered final.

## WorldEdit

`WorldEdit/config.yml` disables WorldEdit's global navigation compass by
setting `navigation-wand.item` to `-1`. Every Annihilation class receives a
Nexus compass, so leaving WorldEdit's default binding enabled would turn that
gameplay item into `/jumpto` or `/thru` for administrators in `/adminmode`.
WorldEdit navigation commands and explicitly bound tools remain available.

## Paper environment

Installation also applies narrow environment settings directly to the server
root's generated Paper files: Nether loading, End loading, natural spawn
limits, and the vanilla advancement namespace. Existing files are retained in
the timestamped deployment backup before replacement. The plugin independently
enforces the same runtime policy so hosted deployments that receive only the
plugin JAR still block travel, advancements, fire spread, and automatic
creature spawns.
