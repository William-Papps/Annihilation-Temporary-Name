# Annihilation Anticheat Bridge

This project provides a Paper 1.21.11 reporting and targeted-prevention bridge
between Annihilation and GrimAC. It observes exactly three signals:

- `Simulation` for movement;
- `Reach` for combat reach; and
- `FastBreak` for block-breaking speed.

Movement and unrelated Grim flags are cancelled by the bridge. Configured
Reach and FastBreak flags may complete so Grim can cancel the invalid packet;
they still become the same project evidence. Every Grim command event is
cancelled, global setbacks remain disabled, and packet modification is denied
to every other check. It contains no kick, ban, movement-setback, or
punishment-command path.

The deployable project jar is:

`anticheat-bridge/build/libs/AnnihilationAnticheatBridge-0.1.0-SNAPSHOT.jar`

GrimAC 2.3.73 is a separate runtime plugin. The repository-root `start.bat` downloads the
official pinned artifact, verifies its SHA-256, builds both project jars, removes
the obsolete PacketEvents/custom-engine deployment, starts Paper, and starts the
optional Discord bot when its `.env` exists.

Build all modules with:

```powershell
.\gradlew.bat clean build --console=plain --warning-mode=all
```

The parent repository's `.\gradlew.bat clean build` also runs this complete
build.

Start with [DeploymentGuide.md](DeploymentGuide.md),
[DeploymentManifest.md](DeploymentManifest.md),
[CheckAllowlist.md](CheckAllowlist.md),
[AnnihilationExemptions.md](AnnihilationExemptions.md), and
[TestingMatrix.md](TestingMatrix.md).

The former custom PacketEvents engine remains in source as research material,
but it is not deployed. No project licence has been selected; third-party terms
are recorded in [Licensing.md](Licensing.md).
