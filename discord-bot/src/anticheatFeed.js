import { EmbedBuilder } from 'discord.js';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const botRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const cursorFile = resolve(botRoot, '.anticheat-cursor');
const installedConfig = resolve(
  botRoot, '..', '..', 'plugins', 'AnnihilationAnticheat', 'config.yml');
const sourceConfig = resolve(
  botRoot, '..', '..', 'AnnihilationAnticheat', 'anticheat-bridge',
  'src', 'main', 'resources', 'config.yml');
const colours = {
  LOW: 0x808080,
  MEDIUM: 0xf1c40f,
  HIGH: 0xe67e22,
  CRITICAL: 0xe74c3c,
};

function scalar(text) {
  const value = text.trim().replace(/^['"]|['"]$/g, '');
  if (value === 'true') return true;
  if (value === 'false') return false;
  return /^\d+$/.test(value) ? Number(value) : value;
}

export function loadFeedConfig(environment = process.env, configPath = null) {
  const values = {};
  const parents = [];
  const path = configPath ?? (existsSync(installedConfig) ? installedConfig : sourceConfig);
  for (const raw of readFileSync(path, 'utf8').split(/\r?\n/)) {
    if (!raw.trim() || raw.trimStart().startsWith('#')) continue;
    const match = raw.match(/^(\s*)([^:]+):(?:\s*(.*))?$/);
    if (!match) continue;
    const depth = Math.floor(match[1].length / 2);
    parents.length = depth;
    const key = match[2].trim();
    if (!match[3]) {
      parents[depth] = key;
      continue;
    }
    values[[...parents, key].join('.')] = scalar(match[3]);
  }

  const configuredSecretFile =
    String(values['discord.feed.secret-file'] ?? 'feed-secret.key');
  const secretFile = environment.ANTICHEAT_FEED_KEY_FILE?.trim()
    ? resolve(environment.ANTICHEAT_FEED_KEY_FILE.trim())
    : resolve(dirname(path), configuredSecretFile);
  const fileSecret = existsSync(secretFile)
    ? readFileSync(secretFile, 'utf8').trim()
    : '';
  const host = values['discord.feed.host'] ?? '127.0.0.1';
  const port = values['discord.feed.port'] ?? 8766;

  return {
    enabled: values['discord.enabled'] === true,
    url: environment.ANTICHEAT_FEED_URL?.trim() || `http://${host}:${port}`,
    apiKey: environment.ANNIHILATION_AC_FEED_KEY?.trim() || fileSecret,
    channelId: environment.DISCORD_ANTICHEAT_CHANNEL_ID?.trim()
      || String(values['discord.channel-id'] ?? ''),
  };
}

function value(input, fallback = 'unknown') {
  const result = String(input ?? fallback);
  return result.length > 1024 ? `${result.slice(0, 1021)}...` : result;
}

function finiteNumber(input, decimals = 1) {
  const number = Number(input);
  return Number.isFinite(number) ? number.toFixed(decimals) : 'unknown';
}

function friendlyIdentifier(input) {
  return value(input)
    .replace(/^minecraft:/i, '')
    .replaceAll('_', ' ')
    .toLowerCase()
    .replace(/\b\w/g, letter => letter.toUpperCase());
}

function isKnown(input) {
  return input !== undefined
    && input !== null
    && String(input).trim() !== ''
    && String(input).toLowerCase() !== 'unknown';
}

export function describeFinding(event) {
  const identity = `${event.check ?? ''} ${event.family ?? ''}`.toLowerCase();
  if (identity.includes('bridge_test') || identity.includes('pipeline test')) {
    return {
      title: 'Alert connection test',
      detail: 'An administrator tested the anticheat alert connection for this player.',
    };
  }
  if (identity.includes('reach') || identity.includes('combat')) {
    return {
      title: 'Possible extended reach',
      detail: 'A melee attack appeared to connect from farther away than expected.',
    };
  }
  if (identity.includes('fastbreak') || identity.includes('fast break')
      || identity.includes('mining')) {
    return {
      title: 'Possible fast breaking',
      detail: 'Blocks appeared to be broken faster than expected for the tool and conditions.',
    };
  }
  if (identity.includes('simulation') || identity.includes('movement')) {
    return {
      title: 'Unusual movement',
      detail: 'Movement repeatedly differed from the server physics Grim expected.',
    };
  }
  return {
    title: 'Unusual player activity',
    detail: 'The server recorded repeated activity that needs an administrator to review.',
  };
}

export function makeEmbed(event) {
  const severity = String(event.severity ?? 'LOW').toUpperCase();
  const finding = describeFinding(event);
  const context = [event.team, event.class, event.phase]
    .filter(isKnown)
    .map(friendlyIdentifier);
  const who = context.length > 0
    ? `${value(event.player)}\n${context.join(' | ')}`
    : value(event.player);
  const place = isKnown(event.map)
    ? friendlyIdentifier(event.map)
    : friendlyIdentifier(event.world);
  const where = `${place}\nX ${finiteNumber(event.x)} | `
    + `Y ${finiteNumber(event.y)} | Z ${finiteNumber(event.z)}`;
  const count = Number(event.evidenceCount);
  const countText = Number.isFinite(count)
    ? `${count} related ${count === 1 ? 'flag' : 'flags'}`
    : 'Evidence count unavailable';
  const grouped = Number(event.additionalTriggers);
  const groupedText = Number.isFinite(grouped) && grouped > 0
    ? ` | ${grouped} grouped`
    : '';
  const ping = Number(event.pingMillis);
  const pingText = Number.isFinite(ping) ? `\nPing ${Math.round(ping)} ms` : '';
  const eventId = value(event.eventId ?? event.evidenceId);
  const timestamp = new Date(event.timestamp);
  const embed = new EmbedBuilder()
    .setTitle(`${severity} | ${finding.title}`)
    .setColor(colours[severity] ?? colours.LOW)
    .setDescription(`**${value(event.player)}** - ${finding.detail}`)
    .addFields(
      { name: 'Who', value: who, inline: true },
      { name: 'Where', value: where, inline: true },
      {
        name: 'Evidence',
        value: `${countText}${groupedText} | score `
          + `${finiteNumber(event.violationLevel)}${pingText}`,
      },
    )
    .setFooter({
      text: `Observation only - no automatic punishment | ${eventId}`,
    });
  if (!Number.isNaN(timestamp.getTime())) {
    embed.setTimestamp(timestamp);
  }
  return embed;
}

function readCursor() {
  if (!existsSync(cursorFile)) return { sequence: 0, instanceId: null };
  const raw = readFileSync(cursorFile, 'utf8').trim();
  try {
    const parsed = JSON.parse(raw);
    return Number.isSafeInteger(parsed.sequence) && parsed.sequence >= 0
      ? { sequence: parsed.sequence, instanceId: parsed.instanceId ?? null }
      : { sequence: 0, instanceId: null };
  } catch {
    const legacy = Number(raw);
    return {
      sequence: Number.isSafeInteger(legacy) && legacy >= 0 ? legacy : 0,
      instanceId: null,
    };
  }
}

export function startAnticheatSubscriber(client) {
  let stopped = false;
  let cursor = readCursor();
  let retryDelay = 5000;
  const poll = async () => {
    if (stopped) return;
    try {
      const config = loadFeedConfig();
      if (config.enabled && config.apiKey) {
        const response = await fetch(
          `${config.url}/events?after=${cursor.sequence}&limit=25`,
          {
            headers: { 'X-API-Key': config.apiKey },
            signal: AbortSignal.timeout(3000),
          },
        );
        if (!response.ok) throw new Error(`event feed returned ${response.status}`);
        const instanceId = response.headers.get('x-feed-instance');
        if (cursor.instanceId && instanceId && cursor.instanceId !== instanceId) {
          cursor = { sequence: 0, instanceId };
          writeFileSync(cursorFile, JSON.stringify(cursor), 'utf8');
          return;
        }
        cursor.instanceId = instanceId ?? cursor.instanceId;
        for (const event of await response.json()) {
          const channelId = config.channelId || String(event.channelId);
          const channel = await client.channels.fetch(channelId);
          if (!channel?.isTextBased()) {
            throw new Error(`configured channel ${channelId} is not text based`);
          }
          const mention = event.mentionRoleEnabled && event.mentionRoleId
            ? `<@&${event.mentionRoleId}>`
            : undefined;
          await channel.send({
            content: mention,
            embeds: [makeEmbed(event)],
            allowedMentions: {
              parse: [],
              roles: mention ? [String(event.mentionRoleId)] : [],
            },
          });
          cursor.sequence = Number(event.sequence);
          writeFileSync(cursorFile, JSON.stringify(cursor), 'utf8');
        }
        retryDelay = 5000;
      }
    } catch (error) {
      console.warn(`[anticheat-feed] ${error.message}`);
      retryDelay = Math.min(60000, retryDelay * 2);
    } finally {
      if (!stopped) setTimeout(poll, retryDelay).unref();
    }
  };
  poll();
  return () => {
    stopped = true;
  };
}
