# Deployment Guide

## Supported stack

- Java 21
- Paper 1.21.11
- locally built `AnnihilationPlugin`
- locally built `AnnihilationAnticheatBridge`
- official GrimAC 2.3.73 Bukkit artifact
- optional Node.js Discord bot

Exact versions, official origins, and integrity information are in
[DeploymentManifest.md](DeploymentManifest.md).

Do not install the legacy `AnnihilationAnticheat` custom-engine jar or a
standalone PacketEvents jar.

## One-click local deployment

From the repository root, run `start.bat`. The local `paper.jar`, `plugins/`,
and server configuration live in the repository's parent directory.

The launcher:

1. confirms Java 21 and the Minecraft EULA;
2. builds and tests both local projects;
3. deploys only successful game and bridge builds;
4. downloads GrimAC 2.3.73 from the official Modrinth CDN;
5. verifies SHA-256
   `a095331a8ba47286b27bdb9b51f0d35ae4a227632a2c50b25cedba85439f1810`;
6. removes obsolete project-anticheat and PacketEvents jars;
7. starts the optional bot when `discord-bot/.env` and Node.js exist; and
8. starts Paper.

For build and deployment without starting Paper:

```powershell
.\Start-Annihilation.ps1 -DeployOnly
```

## Hosted deployment

Build locally:

```powershell
cd C:\path\to\AnnihilationPlugin
.\gradlew.bat clean build --console=plain --warning-mode=all
```

Upload:

- `build/libs/AnnihilationPlugin-*.jar`
- `anticheat/anticheat-bridge/build/libs/AnnihilationAnticheatBridge-*.jar`
- the separately downloaded and checksum-verified GrimAC 2.3.73 jar

Remove old anticheat and standalone PacketEvents jars before restarting. Never
hot-reload anticheat engines.

## First-start verification

After a complete restart:

1. confirm both `GrimAC` and `AnnihilationAnticheat` are enabled;
2. run `/ac status` and confirm `PREVENT+REPORT`, Reach/FastBreak true,
   punishments false, and movement setbacks false;
3. run `/ac checks` and confirm Simulation is report-only and exactly Reach and
   FastBreak have targeted prevention;
4. run `/ac health` and confirm no queue/storage drops;
5. join with a normal account and ensure movement, combat, and mining are not
   altered;
6. run `/ac testalert <player>` and match its event ID in staff chat, local JSON,
   and Discord when enabled;
7. perform the legitimate and invalid Reach/FastBreak scenarios in
   `TestingMatrix.md`, confirming invalid actions are cancelled and every
   finding has local evidence.

An upgrade from the retired custom engine logs a legacy-config migration and
creates `plugins/AnnihilationAnticheat/config.legacy-v2.yml`. Retain that backup
until the new bridge configuration has been reviewed.

If the bridge fails to enable, stop the server and remove Grim until the bridge
problem is fixed. Do not operate Grim alone under this prevention contract.

## Rollback

Stop Paper, back up both plugin data directories, remove the bridge and Grim
jars, then restart. Restore the former custom engine only for deliberate
research comparison and restore its matching PacketEvents dependency. Never run
both project anticheat engines simultaneously.
