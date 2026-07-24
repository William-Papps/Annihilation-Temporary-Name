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

export function makeEmbed(event) {
  const aggregated = event.additionalTriggers > 0
    ? ` (+${event.additionalTriggers} aggregated)`
    : '';
  return new EmbedBuilder()
    .setTitle(`Annihilation Anticheat — ${value(event.severity)}`)
    .setColor(colours[event.severity] ?? colours.LOW)
    .setDescription(
      `**OBSERVE ONLY** — ${value(event.player)} triggered `
      + `**${value(event.check)}**${aggregated}`)
    .addFields(
      { name: 'Player', value: value(event.player), inline: true },
      { name: 'UUID', value: value(event.uuid), inline: true },
      { name: 'Check', value: value(event.check), inline: true },
      {
        name: 'Engine',
        value: `${value(event.engine)} ${value(event.engineVersion)}`,
        inline: true,
      },
      { name: 'Evidence Family', value: value(event.family), inline: true },
      { name: 'Severity', value: value(event.severity), inline: true },
      {
        name: 'Confidence',
        value: `${Math.round(Number(event.confidence) * 100)}%`,
        inline: true,
      },
      {
        name: 'Violation Level',
        value: Number(event.violationLevel).toFixed(1),
        inline: true,
      },
      { name: 'Evidence Count', value: value(event.evidenceCount), inline: true },
      {
        name: 'Class / Team / Phase',
        value: `${value(event.class)} / ${value(event.team)} / ${value(event.phase)}`,
        inline: true,
      },
      {
        name: 'World / Coordinates',
        value: `${value(event.world)} @ ${Number(event.x).toFixed(2)}, `
          + `${Number(event.y).toFixed(2)}, ${Number(event.z).toFixed(2)}`,
      },
      {
        name: 'Connection',
        value: `Ping ${value(event.pingMillis)} ms • `
          + `Tick ${Number(event.tickMillis).toFixed(1)} ms`,
        inline: true,
      },
      { name: 'Trusted Actions', value: value(event.trustedActions) },
      { name: 'Grim Evidence', value: value(event.verbose) },
      {
        name: 'Event ID',
        value: `\`${value(event.eventId ?? event.evidenceId)}\``,
        inline: true,
      },
      { name: 'Explanation', value: value(event.explanation) },
    )
    .setFooter({
      text: `Match: ${value(event.match)} • Map: ${value(event.map)}`,
    })
    .setTimestamp(new Date(event.timestamp));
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
