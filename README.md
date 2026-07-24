# Annihilation

A Paper reimplementation of Shotbow's Annihilation, targeting Paper 1.21.11 and
Java 21. The repository contains the Minecraft plugin, its automated tests,
configuration and map resources, project documentation, and the companion
Discord bot.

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
├── discord-bot/            Stats, anticheat-feed, and development-log bot
├── .github/                GitHub automation and pull-request template
├── AGENTS.md               Mandatory instructions for coding agents
├── DEVELOPMENT.md          Developer setup, workflow, testing, and releases
└── HANDOFF.md              Current shared-work status and coordination notes
```

Generated build output, dependencies, IDE state, logs, private environment
files, and unrelated projects are deliberately excluded.

## Prerequisites

- Java 21
- Gradle 9.x
- Paper 1.21.11
- Node.js 18 or later when running or testing the Discord bot
- The separate `AnnihilationAnticheat` project in a sibling directory

The current Gradle build consumes the anticheat API through a composite build.
Use this directory layout:

```text
Minecraft/
├── AnnihilationPlugin/
└── AnnihilationAnticheat/
```

The anticheat remains a separate project. Its deployed `anticheat-bridge`
depends on the separately installed, pinned GrimAC 2.3.73 release; the legacy
custom detector and standalone PacketEvents jar are not deployed. Grim and
other third-party binaries must not be committed here.

## Build and test

From the repository root:

```powershell
gradle clean build --console=plain --warning-mode=all
```

The game plugin is produced under:

```text
build/libs/
```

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
| [GameplayAudit.md](GameplayAudit.md) | Official non-class gameplay research and implementation status |
| [ConfigurationAudit.md](ConfigurationAudit.md) | Configuration ownership, gaps, and migration decisions |
| [ClassResearch.md](ClassResearch.md) | Sourced class behavior and implementation evidence |
| [ImplementedClasses.md](ImplementedClasses.md) | Class completion criteria and current status |
| [RemainingClasses.md](RemainingClasses.md) | Remaining class verification and dependency work |
| [KnownDifferences.md](KnownDifferences.md) | Conflicts, unknowns, provisional behavior, and Paper limitations |
| [ImplementationPlan.md](ImplementationPlan.md) | Historical and current staged implementation checkpoints |
| [DEVELOPMENT.md](DEVELOPMENT.md) | Local setup, Git workflow, tests, and manual release process |
| [HANDOFF.md](HANDOFF.md) | Shared branch ownership, completed work, and next objectives |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Commit and pull-request expectations |

Official Shotbow behavior takes precedence over convenience. Missing mechanics
must be documented rather than silently invented.
