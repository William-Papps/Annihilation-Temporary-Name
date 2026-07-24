# Tracked server configuration

`start.bat` deploys the files in this directory alongside the built project
plugins. These files are the shared source of truth for third-party plugin
behavior; editing a generated file under the live server's `plugins/` directory
will be overwritten the next time the launcher runs.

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

The supplied archive also contained KnockbackSync runtime configuration but no
plugin binary. It is intentionally not deployed: its stable upstream release
does not list Paper 1.21.11 support, while OldCombatMechanics already owns the
configured legacy player knockback.
