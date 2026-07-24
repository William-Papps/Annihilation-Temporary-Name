import { config } from 'dotenv';
config();

function requireEnv(name) {
  const val = process.env[name];
  if (!val) throw new Error(`Missing required environment variable: ${name}`);
  return val;
}

export default {
  discordToken: requireEnv('DISCORD_TOKEN'),
  clientId: requireEnv('CLIENT_ID'),
  guildId: process.env.GUILD_ID ?? null,
  statsApiBaseUrl: process.env.STATS_API_BASE_URL ?? 'http://localhost:8765',
  statsApiKey: requireEnv('STATS_API_KEY'),
  devlogChannelId: process.env.DEVLOG_CHANNEL_ID?.trim() || null,
  githubRepository:
    process.env.GITHUB_REPOSITORY?.trim() ||
    'William-Papps/Annihilation-Temporary-Name',
};
