import { REST, Routes, SlashCommandBuilder } from 'discord.js';
import { config } from 'dotenv';
config();

const commands = [
  new SlashCommandBuilder()
    .setName('stats')
    .setDescription("Look up a player's Annihilation stats")
    .addStringOption(opt =>
      opt
        .setName('player')
        .setDescription('Player name or UUID')
        .setRequired(true)
    )
    .toJSON(),
];

const rest = new REST().setToken(process.env.DISCORD_TOKEN);

const clientId = process.env.CLIENT_ID;
const guildId = process.env.GUILD_ID;

if (!clientId || !process.env.DISCORD_TOKEN) {
  console.error('DISCORD_TOKEN and CLIENT_ID must be set in .env');
  process.exit(1);
}

try {
  console.log('Registering slash commands...');
  if (guildId) {
    await rest.put(Routes.applicationGuildCommands(clientId, guildId), { body: commands });
    console.log(`Guild commands registered for guild ${guildId} (active instantly).`);
  } else {
    await rest.put(Routes.applicationCommands(clientId), { body: commands });
    console.log('Global commands registered (may take up to 1 hour to propagate).');
  }
} catch (err) {
  console.error('Failed to register commands:', err);
  process.exit(1);
}
