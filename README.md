# Annihilation

A Paper reimplementation of Shotbow's Annihilation, targeting Paper 1.21.11 and
Java 21. The repository contains the Minecraft plugin, its automated tests,
configuration and map resources, project documentation, and the companion
Discord bot. The complete anticheat reporting and targeted-prevention source
and deployment launcher are tracked in the same repository.

The class framework and all current kits are already established. Unless a task
explicitly concerns a kit, new work should extend the non-class gameplay,
lobby, match, map, boss, progression, presentation, and deployment systems
without redesigning class behavior.

## Repository contents

```text
.
├── src/main/java/          Paper plugin source
├── src/main/resources/     Plugin configuration, menus, maps, and assets
├── src/test/java/          Automated plugin tests
├── anticheat/              Grim bridge, API, evidence pipeline, tests, and docs
├── discord-bot/            Stats, anticheat-feed, and development-log bot
├── start.bat               Runtime-only Paper and Discord startup
├── verify.bat              Coding-agent build and verification entry point
├── install-plugin.bat      Verified local runtime installation
├── .github/                GitHub automation and pull-request template
├── AGENTS.md               Mandatory instructions for coding agents
├── DEVELOPMENT.md          Developer setup, workflow, testing, and releases
└── HANDOFF.md              Current shared-work status and coordination notes
```

Generated build output, dependencies, IDE state, logs, private environment
files, and unrelated projects are deliberately excluded.

Tracked server presentation and third-party plugin settings live under
`server-config/`; the third-party JARs themselves remain external dependencies.

## Prerequisites

- Java 21
- Included Gradle wrapper (or a compatible Gradle 9.x installation)
- Paper 1.21.11
- Node.js 18 or later when running or testing the Discord bot

The root build consumes the tracked `anticheat/anticheat-api` through an
in-repository composite build and validates every anticheat module. The deployed
`anticheat-bridge` depends on the separately installed, pinned GrimAC 2.3.73
release; the legacy custom detector and standalone PacketEvents jar are not
deployed. Grim and other third-party binaries must not be committed.

## Build and test

From the repository root:

```powershell
.\gradlew.bat clean build --console=plain --warning-mode=all
```

The game plugin is produced under:

```text
build/libs/
```

The anticheat bridge is produced under:

```text
anticheat/anticheat-bridge/build/libs/
```

For a local server whose `paper.jar`, `plugins/`, and `eula.txt` are in the
repository's parent directory, the server owner runs only `start.bat`. It
performs quick installed-file, pinned-hash, Java, EULA, server-configuration,
and optional Discord dependency checks; applies pending world replacements;
starts the configured Discord bot; then starts Paper. It never invokes Gradle,
npm installation/tests, downloads, static checks, or compilation.

The coding workflow runs `verify.bat` and then `install-plugin.bat` before
handoff. Verification performs the complete clean Gradle build, anticheat
suite, Discord dependency install/tests, and launcher checks before writing an
ignored hash manifest. Installation accepts only those exact verified
artifacts, backs up existing runtime files, atomically installs stable plugin
names, removes duplicate versions, installs the checksum-pinned Grim,
OldCombatMechanics, KnockbackSync, and WorldEdit dependencies, deploys tracked
configuration and the server icon, and registers Discord commands when the
private bot environment exists.
WorldEdit is included as an operator tool for the isolated map-workshop
workflow documented in
[MapWorkshop.md](MapWorkshop.md).

Hosted players can inspect their locked match setup with `/gamerules`.
Operators use `/gameadmin list`, `inspect`, `stop`, `join`, `cleanup`, or
`voting-status`; these actions require the corresponding
`annihilation.admin.games` permissions.

For the Discord bot:

```powershell
cd discord-bot
npm ci
npm test
```

See [DEVELOPMENT.md](DEVELOPMENT.md) for the complete setup, branch, review,
deployment, and troubleshooting workflow.

## Collaboration

`main` is the shared stable baseline. Each developer and coding agent works on
an independent branch and merges through a pull request.

Before beginning work:

1. Read [AGENTS.md](AGENTS.md).
2. Read [HANDOFF.md](HANDOFF.md).
3. Check `git status` and the current branch.
4. Read the task-specific documents from the index below.
5. Confirm that no other branch owns the same high-conflict subsystem.

Commit messages require a plain-language body because GitHub publishes it to
the private Discord development-log channel.

## Documentation index

| Document | Purpose |
|---|---|
| [PROJECT.md](PROJECT.md) | Product scope, accuracy policy, current state, and roadmap |
| [Architecture.md](Architecture.md) | Current technical architecture and extension boundaries |
| [MultiGameArchitecture.md](MultiGameArchitecture.md) | Audited singleton boundaries and the eight-milestone instance migration contract |
| [GameplayAudit.md](GameplayAudit.md) | Official non-class gameplay research and implementation status |
| [RankProgression.md](RankProgression.md) | Rank XP currency boundary, thresholds, rewards, commands, persistence, and verification |
| [MapWorkshop.md](MapWorkshop.md) | In-game void-world, editable-copy, publication, and activation workflow |
| [ConfigurationAudit.md](ConfigurationAudit.md) | Configuration ownership, gaps, and migration decisions |
| [ClassResearch.md](ClassResearch.md) | Sourced class behavior and implementation evidence |
| [ImplementedClasses.md](ImplementedClasses.md) | Class completion criteria and current status |
| [RemainingClasses.md](RemainingClasses.md) | Remaining class verification and dependency work |
| [KnownDifferences.md](KnownDifferences.md) | Conflicts, unknowns, provisional behavior, and Paper limitations |
| [ImplementationPlan.md](ImplementationPlan.md) | Historical and current staged implementation checkpoints |
| [DEVELOPMENT.md](DEVELOPMENT.md) | Local setup, Git workflow, tests, and manual release process |
| [HANDOFF.md](HANDOFF.md) | Shared branch ownership, completed work, and next objectives |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Commit and pull-request expectations |
| [anticheat/README.md](anticheat/README.md) | Anticheat architecture, safety boundary, deployment, and validation |

Official Shotbow behavior takes precedence over convenience. Missing mechanics
must be documented rather than silently invented.
