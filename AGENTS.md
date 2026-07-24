# Coding Agent Contract

These instructions apply to every coding agent operating anywhere in this
repository.

## Start-of-task protocol

Before editing:

1. Run `git status --short --branch`.
2. Confirm that the current branch is not `main`.
3. Read `README.md`, `PROJECT.md`, `Architecture.md`, and `HANDOFF.md`.
4. Read every task-specific audit, plan, or known-difference entry relevant to
   the requested subsystem.
5. Inspect the existing implementation and tests before proposing a replacement.
6. Check remote changes before starting if network access is available.

Do not discard, overwrite, stage, or commit another developer's work. If the
working tree is unexpectedly dirty, identify ownership before proceeding.

## Branch ownership

- `main` is a stable shared baseline, not a working branch.
- One developer or agent owns each feature branch at a time.
- Use a short branch such as `will/lobby`, `collab/map-import`, or
  `codex/boss-arena`.
- Do not have two agents edit the same branch or worktree concurrently.
- Do not force-push a shared branch.
- Merge through a pull request after validation.
- Resolve overlapping work by agreeing on subsystem ownership before editing.

Update `HANDOFF.md` when taking or releasing ownership of a substantial
subsystem. Do not use it as a minute-by-minute log.

## Scope boundaries

The class framework and kits are established. Unless the user explicitly asks
for a kit change:

- do not rebalance or re-research class abilities;
- do not rewrite `classes/` or class YAML files;
- integrate through narrow services or adapters outside the class package;
- preserve loadouts, cooldowns, item identity, lifecycle cleanup, and tests.

Extend existing match, team, map, nexus, phase, configuration, presentation,
movement, combat, and progression abstractions before creating parallel
systems. Avoid giant switches, map-name conditionals, duplicated event owners,
or unrelated rewrites.

`AnnihilationPlugin.java` is currently a high-conflict file. Keep edits narrow,
extract cohesive services gradually, and call out unavoidable overlap in the
pull request.

## Research and accuracy

For Shotbow behavior:

1. Use the current official Shotbow Wiki.
2. Verify with newer official changelogs, announcements, or developer posts.
3. Use older official sources only when current sources are silent.
4. Use community material only after official sources are exhausted.

Record source URLs, source date/version, conflicts, and the selected behavior in
the appropriate audit or `KnownDifferences.md`. Never present an inferred value
as official.

Do not repeat completed class research unless an official discrepancy directly
affects the task.

## Implementation rules

- Preserve public behavior outside the requested scope.
- Prefer small services, immutable data, explicit state machines, and typed
  configuration.
- Keep Bukkit/Paper world and entity access on the server thread.
- Bound filesystem scans, world searches, caches, and scheduled work.
- Treat templates as immutable and runtime worlds as disposable instances.
- Validate paths before recursive copy, move, or deletion.
- Keep secrets and environment-specific values outside tracked files.
- Do not add generated JARs, Gradle output, `node_modules`, logs, server worlds,
  `.env`, IDE state, or unrelated projects.
- Never use `/reload` as a verification method.

## Required validation

Use the smallest relevant test first, then the complete suite before handoff.

Plugin:

```powershell
.\gradlew.bat clean build --console=plain --warning-mode=all
```

Discord bot:

```powershell
cd discord-bot
npm ci
npm test
```

The anticheat is tracked under `anticheat/` and participates in the root build.
Do not replace its API with an arbitrary downloaded JAR or deploy its legacy
`anticheat-paper` module.

For gameplay changes, add focused automated tests and document any manual Paper
scenarios still required. Never claim live multiplayer verification that was
not performed.

## Documentation and handoff

Update documentation in the same commit as behavior:

- `PROJECT.md` for user-visible project state;
- `Architecture.md` for new services and ownership boundaries;
- `GameplayAudit.md` for non-class official findings;
- class documents only for explicit class work;
- `KnownDifferences.md` for unresolved or provisional behavior;
- `HANDOFF.md` for branch ownership and the next safe integration point.

Every final report and pull request must state:

- plain-language outcome;
- files or systems changed;
- tests and builds run;
- manual checks remaining;
- known differences or assumptions;
- migration/configuration impact;
- commit link after pushing.

## Commit messages

Write an imperative subject, a blank line, and a plain-language body. The body
is published automatically to Discord.

```text
Add isolated voting-lobby sessions

Players can now enter a match-specific voting lobby without sharing inventory
or scoreboard state with another match.

Validated with the session tests and a clean Gradle build.
```

Use `[skip devlog]` only when the user explicitly wants no Discord notification.
