# Configuration Guide

The bridge creates
`plugins/AnnihilationAnticheat/config.yml`. Its default configuration is
development-friendly: staff alerts begin at LOW, Discord is disabled, and the
three exact check names are the only forwarded findings.

## Bridge settings

- `observation-only` must be `true`; any other value is rejected.
- `flag-queue-capacity` bounds async Grim-to-Paper ingestion.
- `maximum-drain-per-tick` bounds main-thread enrichment.
- `allowlist` must contain only `Simulation`, `Reach`, and/or `FastBreak`.
- `evidence` controls bounded retention, asynchronous persistence, score decay,
  and severity bands.
- `staff-alerts` controls staff severity, duplicate suppression, and cooldowns.
- `discord` controls the local outbox and authenticated loopback feed. It never
  contacts Discord itself. `minimum-severity` defaults to `MEDIUM`, and
  `movement-minimum-score` defaults to `16.0`; both conditions must pass before
  a real movement detection enters the Discord feed. Score 16 is approximately
  four to five closely grouped invalid observations and decays over time.
- `permissions` defines the project staff nodes.

`/ac reload` validates a full replacement before publishing it. Invalid
configuration leaves the previous snapshot active.

## Feed authentication

On first startup the bridge creates a random 32-byte URL-safe secret at:

`plugins/AnnihilationAnticheat/feed-secret.key`

The file is runtime data and must never be committed. The bot reads that file by
default. For hosted deployments, set the same
`ANNIHILATION_AC_FEED_KEY` environment variable for the server and bot, or point
the bot at a protected file with `ANTICHEAT_FEED_KEY_FILE`.

The feed is restricted to loopback. Use `ANTICHEAT_FEED_URL` only to change the
local port/path. Do not expose the endpoint publicly.

To enable Discord alerts:

1. set `discord.enabled: true` in the bridge config;
2. configure `DISCORD_TOKEN` and `DISCORD_ANTICHEAT_CHANNEL_ID` in the bot's
   untracked `.env`;
3. ensure the bot can read the generated key file or has the matching
   environment secret;
4. restart or `/ac reload`, then run `/ac testalert <online-player>`.

`/ac testalert` is an administrative pipeline check and is delivered even
though its synthetic evidence is LOW. All real Discord detections still obey
`discord.minimum-severity`. LOW events continue to be retained locally and may
be shown to staff when `staff-alerts.minimum-severity` is LOW.

Discord messages intentionally omit raw UUID, engine/version, trusted-action
payloads, verbose Grim text, and the full explanation. They show the severity
and plain-language activity, who, game context, where, an evidence summary, and
the shared event ID. Use `/ac inspect <player>` or the local evidence JSON when
the detailed diagnostic record is needed.

In-game staff alerts likewise say `unusual movement`, `possible extended
reach`, or `possible fast breaking`, show the severity directly, and retain the
click-to-inspect diagnostic path.

## Permissions and commands

- `annihilationanticheat.alerts`: receive/toggle observation alerts.
- `annihilationanticheat.verbose`: toggle full engine text.
- `annihilationanticheat.inspect`: inspect retained evidence.
- `annihilationanticheat.admin`: status, health, allowlist, reload, test alert.

Commands:

- `/ac status`
- `/ac health`
- `/ac checks`
- `/ac alerts`
- `/ac verbose`
- `/ac inspect <player>`
- `/ac reload`
- `/ac testalert [online-player]`

Alerts use `possible`/`unusual` language, and their diagnostic hover or footer
states that they are observation-only. None imply a conviction or punishment.

## Grim settings

Keep Grim's native punishments, webhooks, and staff alerts disabled for this
deployment. Do not grant native Grim alert permissions to staff. The bridge
cancels all flags and applies `grim.nosetback`/`grim.nomodifypacket` globally,
but an operator must not weaken that safety boundary.

Do not install a separate PacketEvents jar. Grim 2.3.73 includes its packet
library internally.
