# Annihilation Discord Bot

The Discord bot provides:

- `/stats` player-stat lookups from the Paper plugin HTTP API, with a required
  Public or Hosted category so one response never combines game types;
- anticheat evidence delivery from the local anticheat feed;
- administrator-only development-log tools; and
- automatic GitHub commit announcements through GitHub Actions.

## Requirements

- Node.js 18 or later
- A Discord application with a bot token
- The Annihilation Paper plugin running when `/stats` is used

The automated GitHub development log does not require the Minecraft server or
the locally hosted bot process to be online. GitHub Actions posts through the
same Discord bot account.

## Local bot setup

### 1. Install dependencies

```bash
cd discord-bot
npm install
```

### 2. Configure environment variables

Copy `.env.example` to `.env` and fill in the values:

| Variable | Description |
|---|---|
| `DISCORD_TOKEN` | Bot token from the Discord Developer Portal |
| `CLIENT_ID` | Discord application ID |
| `GUILD_ID` | Optional server ID for instantly updated guild commands |
| `STATS_API_BASE_URL` | Paper stats API URL |
| `STATS_API_KEY` | Key from the plugin's `stats-api.yml` |
| `DEVLOG_CHANNEL_ID` | Discord channel that receives development updates |
| `GITHUB_REPOSITORY` | GitHub repository in `owner/name` form |
| `ANNIHILATION_AC_FEED_KEY` | Optional anticheat secret; takes precedence over the generated key file |
| `ANTICHEAT_FEED_URL` | Optional feed URL override |
| `ANTICHEAT_FEED_KEY_FILE` | Optional path to the generated `feed-secret.key` |
| `DISCORD_ANTICHEAT_CHANNEL_ID` | Channel that receives anticheat observations; overrides the bridge channel |

Enable Discord Developer Mode and use **Copy Channel ID** to obtain
`DEVLOG_CHANNEL_ID`.

The bot needs these permissions in the development-log channel:

- View Channel
- Send Messages
- Embed Links
- Read Message History

Read Message History lets the GitHub workflow avoid posting the same commit
twice when a workflow is rerun.

The anticheat bridge generates
`plugins/AnnihilationAnticheat/feed-secret.key` on first start. A bot on the
same machine reads that untracked file automatically. For a separate bot host,
copy the value into its private `ANNIHILATION_AC_FEED_KEY` environment
variable. Never commit the key.

### 3. Register slash commands

Run this after adding or changing commands:

```bash
npm run register
```

When `GUILD_ID` is configured, commands update immediately in that server.
Global commands can take up to an hour to propagate.

### 4. Start the bot

```bash
npm start
```

## Commands

### Player statistics

```text
/stats player:<name-or-uuid> category:<both-or-public-or-hosted>
```

The category is optional and defaults to `Both`, producing separate Public and
Hosted embeds. Either category can still be requested alone. Public and Hosted totals
are stored and displayed independently. The plugin exposes stats API schema
version 2; deploy the matching plugin and bot together when upgrading.

### Stats API schema 2

The bot calls:

```text
GET /stats?player=<name-or-uuid>&category=<public-or-hosted>
X-API-Key: <configured key>
```

The response contains `schemaVersion`, canonical `uuid`, display `name`,
mandatory `category`, a `stats` aggregate, and `recentGames` from that same
category. `stats` contains games played, wins/losses, melee/bow/total kills,
deaths, assists, K/D, Nexus damage/hits/heals/final blows, boss damage/kills,
Rank XP earned, kit XP earned, played seconds, and games hosted.

Each recent game contains its session schema version, game/category/map IDs,
optional host UUID, visibility, start/end timestamps, end reason, optional
winning team, starting Nexus HP, modifiers, banned kits, and the queried
player's team, kills, deaths, assists, Nexus damage, and win result. Names are
display metadata only. Private instance whitelist contents are never included.

### Administrator-only development tools

```text
/devlog status
/devlog test
/devlog announce summary:<plain-language text> commit:<optional commit URL>
```

Discord also enforces Administrator as the default permission for `/devlog`.
The bot repeats the permission check at runtime rather than relying only on the
command visibility setting.

## Automatic GitHub commit announcements

The repository workflow `.github/workflows/discord-devlog.yml` runs for every
branch push. Each new commit receives its own Discord embed containing:

- a plain-language explanation;
- author and branch;
- a clickable commit SHA;
- additions, deletions, and file count; and
- a short changed-file list.

The commit body is used as the explanation. If a commit has no body, the
workflow generates a fallback summary from the areas changed, such as gameplay,
maps, tests, configuration, documentation, or Discord integration.

Add these GitHub Actions repository secrets:

1. Open the GitHub repository.
2. Select **Settings → Secrets and variables → Actions**.
3. Create `DISCORD_BOT_TOKEN` with the existing Discord bot token.
4. Create `DISCORD_DEVLOG_CHANNEL_ID` with the destination channel ID.

Do not put either value in a tracked file. The local `.env` remains ignored by
Git.

The workflow uses GitHub's temporary built-in token only to read commit
metadata. It does not require a personal access token.

To intentionally suppress a commit announcement, include `[skip devlog]` in
the commit message.

## Writing useful commit explanations

Both developers and coding agents should use a short subject followed by a
plain-language body:

```text
Add match selector foundation

Players can now see voting and running matches in one menu.
Joining a match also validates its capacity before moving the player.
```

The subject becomes the Discord embed title and the body becomes the
**What changed** section.

## Tests

```bash
npm test
```

Tests cover the commit-message explanation, changed-area fallback, and Discord
embed construction without connecting to Discord or GitHub.

## Security notes

- Never commit `.env`.
- Never print the Discord token in workflow logs.
- Keep `/devlog` administrator-only.
- Restrict the bot to the intended development-log channel.
- Rotate the Discord bot token immediately if it is ever exposed.
