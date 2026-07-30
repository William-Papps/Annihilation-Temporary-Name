import { Client, GatewayIntentBits, EmbedBuilder, Colors } from 'discord.js';
import config from './config.js';
import { fetchStats } from './statsApi.js';
import { categoryLabel, statsCategories } from './statsContract.js';
import { startAnticheatSubscriber } from './anticheatFeed.js';
import { handleDevlogCommand } from './devlog/devlogCommand.js';

const client = new Client({ intents: [GatewayIntentBits.Guilds] });

client.once('ready', () => {
  console.log(`Ready — logged in as ${client.user.tag}`);
});

client.once('ready', () => startAnticheatSubscriber(client));

async function handleStatsCommand(interaction) {
  const player = interaction.options.getString('player', true);
  const category =
    interaction.options.getString('category', false) ?? 'both';
  const categories = statsCategories(category);
  await interaction.deferReply();

  let responses;
  try {
    responses = await Promise.all(
      categories.map(requested => fetchStats(player, requested)),
    );
  } catch (error) {
    const message =
      error.code === 'UNAUTHORIZED'
        ? 'Stats API key is invalid or missing.'
        : error.code === 'NOT_FOUND'
          ? `No stats found for **${player}**.`
          : error.code === 'INCOMPATIBLE'
            ? 'The server and bot stats versions do not match.'
            : error.code === 'INVALID_REQUEST'
              ? 'The stats request was invalid.'
              : 'Stats API is offline or unreachable.';
    await interaction.editReply(`⚠️ ${message}`);
    return;
  }

  const embeds = responses.map(response => {
  const stats = response.stats;
  const label = categoryLabel(response.requestedCategory);
  const latest = response.recentGames[0];
  const embed = new EmbedBuilder()
    .setTitle(`${response.name}'s ${label} Annihilation Stats`)
    .setColor(label === 'Public' ? Colors.Blue : Colors.Purple)
    .addFields(
      { name: 'Games', value: String(stats.gamesPlayed), inline: true },
      { name: 'Wins', value: String(stats.wins), inline: true },
      { name: 'Losses', value: String(stats.losses), inline: true },
      { name: 'Total Kills', value: String(stats.totalKills), inline: true },
      { name: 'Deaths', value: String(stats.deaths), inline: true },
      { name: 'Assists', value: String(stats.assists), inline: true },
      { name: 'Melee Kills', value: String(stats.kills), inline: true },
      { name: 'Bow Kills', value: String(stats.bowKills), inline: true },
      { name: 'K/D', value: stats.kd, inline: true },
      { name: 'Nexus Damage', value: String(stats.nexusDamage), inline: true },
      { name: 'Nexus Hits', value: String(stats.nexusHits), inline: true },
      {
        name: 'Nexus Final Blows',
        value: String(stats.nexusFinalBlows),
        inline: true,
      },
    )
    .setFooter({ text: `UUID: ${response.uuid}` })
    .setTimestamp();

  if (label === 'Hosted') {
    embed.addFields({
      name: 'Games Hosted',
      value: String(stats.gamesHosted),
      inline: true,
    });
  }
  if (latest) {
    embed.addFields({
      name: `Most Recent ${label} Game`,
      value: `${latest.mapId} • ${latest.player.team}`
        + ` • ${latest.player.won ? 'Won' : 'Lost'}`,
      inline: false,
    });
  }

  return embed;
  });

  await interaction.editReply({ embeds });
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
    const response = {
      content: 'The command could not be completed.',
      ephemeral: true,
    };
    if (interaction.deferred || interaction.replied) {
      await interaction.editReply(response);
    } else {
      await interaction.reply(response);
    }
  }
});

client.login(config.discordToken);
