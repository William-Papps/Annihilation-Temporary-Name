# Annihilation Stats Bot

A Discord bot that fetches and displays Minecraft Annihilation player stats from your Paper plugin's HTTP API.

## Requirements

- Node.js 18 or later (uses built-in `fetch`)
- A Discord application with a bot token
- Your Annihilation Paper plugin running with the Stats API enabled

## Setup

### 1. Install dependencies

```bash
cd discord-bot
npm install
```

### 2. Configure environment variables

Copy `.env.example` to `.env` and fill in the values:

```bash
cp .env.example .env
```

| Variable | Description |
|---|---|
| `DISCORD_TOKEN` | Bot token from the Discord Developer Portal |
| `CLIENT_ID` | Application (client) ID from the Developer Portal |
| `GUILD_ID` | *(Optional)* Server ID for instant guild-scoped commands. Leave blank for global commands. |
| `STATS_API_BASE_URL` | Base URL of the Stats API, e.g. `http://your-server-ip:8765` |
| `STATS_API_KEY` | API key from `plugins/AnnihilationPlugin/stats-api.yml` |

### 3. Enable the Stats API in your plugin

In `plugins/AnnihilationPlugin/stats-api.yml`:

```yaml
enabled: true
host: 0.0.0.0
port: 8765
api-key: your_generated_key_here
```

Copy the value of `api-key` into `STATS_API_KEY` in your `.env`.

### 4. Register slash commands

Run this once whenever you add or change commands:

```bash
npm run register
```

If `GUILD_ID` is set the command appears instantly in that server. Without it, global propagation can take up to an hour.

### 5. Start the bot

```bash
npm start
```

## Usage

```
/stats player:<name-or-uuid>
```

Examples:
```
/stats player:Coralanne
/stats player:069a79f4-44e9-4726-a5be-fca90e38aaf5
```

## Embed output

```
Coralanne's Annihilation Stats
────────────────────────────────
Total Kills   │ Melee Kills  │ Bow Kills
4             │ 3            │ 1
Deaths        │ K/D          │
2             │ 2.00         │
Nexus Hits    │ Nexus Final… │
12            │ 1            │
Wins          │ Losses
2             │ 1
────────────────────────────────
UUID: uuid-here
```

## Error messages

| Situation | Bot reply |
|---|---|
| Wrong API key | ⚠️ Stats API key is invalid or missing. |
| Unknown player | ⚠️ No stats found for **PlayerName**. |
| Server unreachable | ⚠️ Stats API is offline or unreachable. |

## Project structure

```
discord-bot/
├── src/
│   ├── config.js            # Loads and validates env vars
│   ├── statsApi.js          # HTTP calls to the plugin API
│   ├── register-commands.js # One-time slash command registration
│   └── index.js             # Bot entry point
├── .env.example
├── package.json
└── README.md
```
