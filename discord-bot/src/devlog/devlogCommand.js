import { PermissionFlagsBits } from 'discord.js';
import config from '../config.js';
import { buildManualEmbed, buildTestEmbed } from './commitNotification.js';

function isAdministrator(interaction) {
  return interaction.inGuild() &&
    interaction.memberPermissions?.has(PermissionFlagsBits.Administrator);
}

async function configuredChannel(client) {
  if (!config.devlogChannelId) {
    throw new Error('DEVLOG_CHANNEL_ID is not configured in the bot .env file.');
  }
  const channel = await client.channels.fetch(config.devlogChannelId);
  if (!channel?.isTextBased() || !('send' in channel)) {
    throw new Error(`Configured development-log channel ${config.devlogChannelId} is not writable.`);
  }
  return channel;
}

function validCommitUrl(value) {
  if (!value) return null;
  try {
    const url = new URL(value);
    const expectedRepository = config.githubRepository.toLowerCase();
    const path = url.pathname.replace(/^\/|\/$/g, '').toLowerCase();
    if (
      url.protocol !== 'https:' ||
      url.hostname.toLowerCase() !== 'github.com' ||
      !path.startsWith(`${expectedRepository}/commit/`)
    ) {
      return null;
    }
    return url.toString();
  } catch {
    return null;
  }
}

async function sendToDevlog(client, embed) {
  const channel = await configuredChannel(client);
  await channel.send({
    embeds: [embed],
    allowedMentions: { parse: [] },
  });
  return channel;
}

export async function handleDevlogCommand(interaction, client) {
  if (!isAdministrator(interaction)) {
    await interaction.reply({
      content: 'This command is restricted to Discord administrators.',
      ephemeral: true,
    });
    return;
  }

  const subcommand = interaction.options.getSubcommand();
  await interaction.deferReply({ ephemeral: true });

  try {
    if (subcommand === 'status') {
      const channel = config.devlogChannelId
        ? `<#${config.devlogChannelId}>`
        : 'Not configured';
      await interaction.editReply([
        '**Development log status**',
        `Channel: ${channel}`,
        `Repository: \`${config.githubRepository}\``,
        'Automatic delivery: GitHub Actions on every pushed branch',
        'Required GitHub secrets: `DISCORD_BOT_TOKEN`, `DISCORD_DEVLOG_CHANNEL_ID`',
      ].join('\n'));
      return;
    }

    if (subcommand === 'test') {
      const channel = await sendToDevlog(client, buildTestEmbed({
        repository: config.githubRepository,
        author: interaction.user.tag,
      }));
      await interaction.editReply(`Test update posted in <#${channel.id}>.`);
      return;
    }

    if (subcommand === 'announce') {
      const summary = interaction.options.getString('summary', true).trim();
      const suppliedUrl = interaction.options.getString('commit');
      const commitUrl = validCommitUrl(suppliedUrl);
      if (suppliedUrl && !commitUrl) {
        await interaction.editReply(
          `Commit must be an HTTPS commit link for \`${config.githubRepository}\`.`,
        );
        return;
      }
      const channel = await sendToDevlog(client, buildManualEmbed({
        summary,
        commitUrl,
        author: interaction.user.tag,
      }));
      await interaction.editReply(`Development update posted in <#${channel.id}>.`);
    }
  } catch (error) {
    console.warn(`[devlog-command] ${error.message}`);
    await interaction.editReply(`Unable to post the development update: ${error.message}`);
  }
}
