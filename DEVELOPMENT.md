# Development Guide

## Local layout

The game plugin and anticheat are one shared repository. Gradle consumes the
tracked anticheat API through an in-repository composite build:

```text
AnnihilationPlugin/
├── anticheat/
├── discord-bot/
└── src/
```

Do not commit machine-specific absolute paths. `settings.gradle` resolves the
anticheat through `anticheat/`.

## Toolchain

- 64-bit Java 21
- Included Gradle wrapper (or Gradle 9.x)
- Git
- Node.js 18+ for the Discord bot
- A stable Paper 1.21.11 server for manual verification

Confirm the toolchain:

```powershell
java -version
gradle --version
node --version
npm --version
```

## Initial setup

```powershell
git clone https://github.com/William-Papps/Annihilation-Temporary-Name.git AnnihilationPlugin
cd AnnihilationPlugin
git switch main
.\gradlew.bat clean build --console=plain --warning-mode=all
```

No second source checkout is required.

The Discord bot is optional for plugin development:

```powershell
cd discord-bot
npm ci
Copy-Item .env.example .env
```

Fill `.env` locally. Never commit it.

## Starting work

Synchronize the stable baseline and create one branch per task:

```powershell
git switch main
git pull --ff-only
git switch -c your-name/short-feature
```

Before editing, record substantial subsystem ownership in `HANDOFF.md`.

Keep commits focused. If a task produces an architectural prerequisite and a
gameplay feature, prefer separate buildable commits.

## Testing

Run focused tests while developing. Before pushing:

```powershell
.\gradlew.bat clean build --console=plain --warning-mode=all
cd discord-bot
npm ci
npm test
```

The Node tests are required only when Discord files or shared notification
formatting changes, but `npm ci` is safe and reproducible.

For the complete local production workflow, the coding agent runs:

```powershell
.\verify.bat
.\install-plugin.bat
```

`verify.bat` performs the warning-enabled clean composite build, Discord
dependency installation/tests, launcher checks, production-JAR identity
validation, and verified SHA-256 manifest generation. `install-plugin.bat`
accepts only artifacts matching that ignored manifest, backs up the current
runtime, atomically installs the game and anticheat bridge under stable names,
installs pinned external dependencies/configuration, and runs the launcher's
validation-only mode. A failed verification never produces a usable manifest
and must never be followed by installation.

The server owner does not run either development script. Normal operation is
always:

```powershell
.\start.bat
```

Startup performs quick runtime checks and starts Discord/Paper only. It never
invokes Gradle, npm installation/tests, downloads, or compilation.

Review the final repository state:

```powershell
git status --short --branch
git diff --check
git diff --stat main...HEAD
```

Scan the staged file list before committing. Private `.env`, build directories,
JARs, logs, worlds, and dependencies must never appear.

## Push and review

```powershell
git push -u origin your-name/short-feature
```

Open a pull request into `main` and complete the repository template. The other
developer should review changes that touch shared lifecycle, match state,
configuration schemas, map formats, or `AnnihilationPlugin.java`.

After merging, delete the feature branch only when no one else is using it.

## Manual hosted release

Build releases only from an up-to-date `main`:

```powershell
git switch main
git pull --ff-only
.\gradlew.bat clean build --console=plain --warning-mode=all
```

Then:

1. Back up the hosted server's plugin data and worlds.
2. Stop Paper completely.
3. Remove the previous Annihilation plugin JAR.
4. Upload the new JAR from `build/libs/`.
5. When the anticheat changes, upload its `anticheat-bridge` JAR and the pinned
   official GrimAC 2.3.73 JAR.
6. For the pre-1.9 combat deployment, install official OldCombatMechanics
   2.5.1 and upload `server-config/OldCombatMechanics/config.yml` to
   `plugins/OldCombatMechanics/config.yml`.
7. Install official KnockbackSync 1.3.6-dev-b141 and upload
   `server-config/KnockbackSync/config.yml` to
   `plugins/KnockbackSync/config.yml`. Do not add a standalone PacketEvents
   JAR; the selected full KnockbackSync artifact contains its relocated
   dependency.
8. Install official WorldEdit 7.3.19 when administrators need the in-game map
   workshop. The local launcher installs the checksum-pinned Bukkit artifact;
   hosted servers require the same WorldEdit JAR to be uploaded separately.
9. Remove the legacy project-anticheat and standalone PacketEvents JARs; the
   pinned Grim Bukkit artifact contains its own packet library.
10. Start Paper normally; do not use `/reload`.
11. Review startup logs, configuration migration messages, map validation, class
   registration, and Discord/anticheat connectivity.
12. Retain the previous known-good JAR for rollback.

For the repository-adjacent local Paper server, the verified
`verify.bat`/`install-plugin.bat` workflow automates steps 3–9 and retains
timestamped backups under `backups/plugin-deployment/`. It installs files for
the next clean Paper restart; it does not hot-reload or alter an already-running
plugin instance.

Uploading the Paper plugin JAR does not update the Node Discord bot. Deploy bot
source separately and restart its Node process when `discord-bot/` changes.
GitHub commit announcements continue independently through GitHub Actions.

## Configuration and data

Tracked files under `src/main/resources` are packaged defaults. Live files under
`plugins/AnnihilationPlugin` belong to the hosted server and must not be copied
back into source without review.

Canonical third-party plugin settings under `server-config/` are deployed
separately from the Annihilation JAR. The local launcher overwrites their live
counterparts so shared changes are explicit and reviewable.

When adding configuration:

- assign ownership to the correct domain document;
- add a typed parser and validation;
- document activation timing;
- preserve existing operator values during migration;
- add parser/migration tests.

## Common build problem

If Gradle reports that `dev.annihilation.anticheat:anticheat-api` cannot be
resolved, confirm that `anticheat/anticheat-api` exists in the clone and that
`settings.gradle` still includes `anticheat`. Do not replace the dependency with
an arbitrary downloaded JAR.
