# Contributing

Development work must branch from `main`. Each developer or coding agent should
use a separate branch and merge through a reviewed pull request.

Read [AGENTS.md](AGENTS.md) and [HANDOFF.md](HANDOFF.md) before beginning.
Setup, testing, and manual deployment are documented in
[DEVELOPMENT.md](DEVELOPMENT.md).

## Commit messages

Every commit should contain:

1. A concise imperative subject.
2. A blank line.
3. One or more plain-language sentences describing the player-visible or
   developer-visible outcome.
4. Relevant validation performed.

Example:

```text
Add safe lobby return handling

Players leaving a match now return to the Annihilation lobby without retaining
match inventory or scoreboard state.

Validated with the lobby session unit tests and a clean Gradle build.
```

GitHub sends this body to the configured Discord development-log channel.
Without a body, the notification falls back to a less detailed summary inferred
from changed file paths.

Include `[skip devlog]` only for a commit that deliberately should not appear in
Discord.

## Safety

- Never commit Discord tokens, API keys, `.env` files, server logs, or build
  output.
- Keep unrelated work in separate commits.
- Do not push directly to `main`.
- Run relevant tests before pushing.
