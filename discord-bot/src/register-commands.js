import {
  PermissionFlagsBits,
  REST,
  Routes,
  SlashCommandBuilder,
} from 'discord.js';
import { config } from 'dotenv';
config();

const commands = [
  new SlashCommandBuilder()
    .setName('stats')
    .setDescription("Look up a player's Annihilation stats")
    .addStringOption(option =>
      option
        .setName('player')
        .setDescription('Player name or UUID')
        .setRequired(true)
    )
    .addStringOption(option =>
      option
        .setName('category')
        .setDescription('Public, Hosted, or both statistics')
        .addChoices(
          { name: 'Both', value: 'both' },
          { name: 'Public', value: 'public' },
          { name: 'Hosted', value: 'hosted' },
        )
        .setRequired(false)
    )
    .toJSON(),
  new SlashCommandBuilder()
    .setName('devlog')
    .setDescription('Admin tools for the GitHub development log')
    .setDMPermission(false)
    .setDefaultMemberPermissions(PermissionFlagsBits.Administrator)
    .addSubcommand(subcommand =>
      subcommand
        .setName('status')
        .setDescription('Show the development-log configuration')
    )
    .addSubcommand(subcommand =>
      subcommand
        .setName('test')
        .setDescription('Post a test update in the development-log channel')
    )
    .addSubcommand(subcommand =>
      subcommand
        .setName('announce')
        .setDescription('Post a manual development update')
        .addStringOption(option =>
          option
            .setName('summary')
            .setDescription('Plain-language explanation of the change')
            .setMinLength(3)
            .setMaxLength(2000)
            .setRequired(true)
        )
        .addStringOption(option =>
          option
            .setName('commit')
            .setDescription('Optional GitHub commit link')
            .setRequired(false)
        )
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
