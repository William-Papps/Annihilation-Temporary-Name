# Anticheat Agent Instructions

These instructions apply to the entire `AnnihilationAnticheat` project.

## Runtime boundary

- `anticheat-bridge` is the only deployable project anticheat.
- GrimAC is a separate, pinned third-party plugin. Never copy, shade, fork, or
  commit its jar/source here.
- Do not deploy `anticheat-paper` or a standalone PacketEvents jar. The former
  custom engine is retained only for research/regression.
- The only forwarded checks are exact `Simulation`, `Reach`, and `FastBreak`.
- Every Grim flag must remain cancelled. Global no-setback and
  no-packet-modification protection must remain active.
- Never add bans, kicks, freezes, teleports, setbacks, packet cancellation,
  punishment commands, or automatic enforcement without a separately approved
  milestone.

## Integration and safety

- Use typed, player-specific, short-lived trusted actions; never class-wide or
  permanent exemptions.
- Do not access Bukkit state from Grim's asynchronous flag callback.
- Keep all queues bounded and all disk/network work off the Paper main thread.
- Local evidence is authoritative; Discord is optional notification.
- Never commit feed secrets, Discord tokens, logs, plugin data, server data,
  build output, or third-party binaries.

## Required verification

Run before handoff:

```powershell
.\gradlew.bat clean build --console=plain --warning-mode=all
```

Compiler warnings are errors. Update `TestingMatrix.md` and
`KnownLimitations.md` honestly; an automated build or startup smoke test is not
live cheat-client or false-positive calibration.

The parent game project must also pass its clean Gradle build after any API
change. Run the bot tests under `../discord-bot` after changing the feed schema.
