import { Client, GatewayIntentBits, EmbedBuilder, Colors } from 'discord.js';
import config from './config.js';
import { fetchStats } from './statsApi.js';
import { startAnticheatSubscriber } from './anticheatFeed.js';
import { handleDevlogCommand } from './devlog/devlogCommand.js';

const client = new Client({ intents: [GatewayIntentBits.Guilds] });

client.once('ready', () => {
  console.log(`Ready — logged in as ${client.user.tag}`);
});

client.once('ready', () => startAnticheatSubscriber(client));

async function handleStatsCommand(interaction) {
  const player = interaction.options.getString('player', true);
  await interaction.deferReply();

  let stats;
  try {
    stats = await fetchStats(player);
  } catch (err) {
    const message =
      err.code === 'UNAUTHORIZED' ? 'Stats API key is invalid or missing.' :
      err.code === 'NOT_FOUND'    ? `No stats found for **${player}**.` :
                                    'Stats API is offline or unreachable.';
    await interaction.editReply(`⚠️ ${message}`);
    return;
  }

  const embed = new EmbedBuilder()
    .setTitle(`${stats.name}'s Annihilation Stats`)
    .setColor(Colors.Blue)
    .addFields(
      { name: 'Total Kills',       value: String(stats.totalKills),      inline: true },
      { name: 'Melee Kills',       value: String(stats.kills),           inline: true },
      { name: 'Bow Kills',         value: String(stats.bowKills),        inline: true },
      { name: 'Deaths',            value: String(stats.deaths),          inline: true },
      { name: 'K/D',               value: stats.kd,                      inline: true },
      { name: '​',                  value: '​',                           inline: true },
      { name: 'Nexus Hits',        value: String(stats.nexusHits),       inline: true },
      { name: 'Nexus Final Blows', value: String(stats.nexusFinalBlows), inline: true },
      { name: '​',                  value: '​',                           inline: true },
      { name: 'Wins',              value: String(stats.wins),            inline: true },
      { name: 'Losses',            value: String(stats.losses),          inline: true },
    )
    .setFooter({ text: `UUID: ${stats.uuid}` })
    .setTimestamp();

  await interaction.editReply({ embeds: [embed] });
}

client.on('interactionCreate', async interaction => {
  if (!interaction.isChatInputCommand()) return;

  try {
    if (interaction.commandName === 'stats') {
      await handleStatsCommand(interaction);
    } else if (interaction.commandName === 'devlog') {
      await handleDevlogCommand(interaction, client);
    }
  } catch (error) {
    console.error(`[interaction:${interaction.commandName}]`, error);
    const response = { content: 'The command could not be completed.', ephemeral: true };
    if (interaction.deferred || interaction.replied) {
      await interaction.editReply(response);
    } else {
      await interaction.reply(response);
    }
  }
});

client.login(config.discordToken);
