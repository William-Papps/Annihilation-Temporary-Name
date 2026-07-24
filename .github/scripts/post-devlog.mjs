import { readFile } from 'node:fs/promises';
import { buildCommitEmbed } from '../../discord-bot/src/devlog/commitNotification.js';

const discordToken = process.env.DISCORD_BOT_TOKEN;
const channelId = process.env.DISCORD_DEVLOG_CHANNEL_ID;
const githubToken = process.env.GITHUB_TOKEN;
const repository = process.env.GITHUB_REPOSITORY;
const eventPath = process.env.GITHUB_EVENT_PATH;
const apiUrl = process.env.GITHUB_API_URL || 'https://api.github.com';

if (!discordToken || !channelId) {
  console.warn(
    'Development log skipped: DISCORD_BOT_TOKEN and DISCORD_DEVLOG_CHANNEL_ID must be configured as GitHub repository secrets.',
  );
  process.exit(0);
}

if (!githubToken || !repository || !eventPath) {
  throw new Error('GitHub Actions did not provide the required event environment.');
}

const event = JSON.parse(await readFile(eventPath, 'utf8'));
const branch = String(event.ref || process.env.GITHUB_REF || '')
  .replace(/^refs\/heads\//, '') || 'unknown';

const pushedCommits = Array.isArray(event.commits) && event.commits.length
  ? event.commits
  : [{
      id: event.after || process.env.GITHUB_SHA,
      message: event.head_commit?.message || 'Manually requested development-log update',
      timestamp: event.head_commit?.timestamp || new Date().toISOString(),
      author: event.head_commit?.author,
      url: event.head_commit?.url,
    }];

function githubHeaders() {
  return {
    Accept: 'application/vnd.github+json',
    Authorization: `Bearer ${githubToken}`,
    'X-GitHub-Api-Version': '2022-11-28',
    'User-Agent': 'annihilation-discord-devlog',
  };
}

function discordHeaders() {
  return {
    Authorization: `Bot ${discordToken}`,
    'Content-Type': 'application/json',
    'User-Agent': 'DiscordBot (https://github.com/William-Papps/Annihilation-Temporary-Name, 1.0)',
  };
}

async function fetchCommit(sha) {
  const response = await fetch(`${apiUrl}/repos/${repository}/commits/${sha}`, {
    headers: githubHeaders(),
  });
  if (!response.ok) {
    throw new Error(`GitHub commit lookup failed for ${sha}: ${response.status}`);
  }
  return response.json();
}

async function alreadyPosted(commitUrl) {
  if (!commitUrl) return false;
  let response;
  try {
    response = await fetch(
      `https://discord.com/api/v10/channels/${channelId}/messages?limit=100`,
      { headers: discordHeaders() },
    );
  } catch (error) {
    console.warn(`Could not check Discord for duplicate commits: ${error.message}`);
    return false;
  }
  if (!response.ok) {
    console.warn(
      `Could not check recent Discord messages for duplicates (${response.status}); posting anyway.`,
    );
    return false;
  }
  const messages = await response.json();
  return messages.some(message =>
    Array.isArray(message.embeds) &&
    message.embeds.some(embed => embed.url === commitUrl),
  );
}

async function postMessage(embed) {
  for (let attempt = 1; attempt <= 4; attempt++) {
    const response = await fetch(
      `https://discord.com/api/v10/channels/${channelId}/messages`,
      {
        method: 'POST',
        headers: discordHeaders(),
        body: JSON.stringify({
          embeds: [embed],
          allowed_mentions: { parse: [] },
        }),
      },
    );

    if (response.ok) return;
    if (response.status === 429 && attempt < 4) {
      const rateLimit = await response.json();
      const retryAfterMs = Math.ceil(Number(rateLimit.retry_after || 1) * 1000);
      await new Promise(resolve => setTimeout(resolve, retryAfterMs));
      continue;
    }
    const detail = await response.text();
    throw new Error(`Discord post failed (${response.status}): ${detail.slice(0, 500)}`);
  }
}

for (const pushed of pushedCommits) {
  const sha = pushed.id || pushed.sha;
  if (!sha || /\[skip devlog\]/i.test(pushed.message || '')) continue;

  let commit;
  try {
    commit = await fetchCommit(sha);
  } catch (error) {
    console.warn(error.message);
    commit = null;
  }

  const url = commit?.html_url || pushed.url ||
    `https://github.com/${repository}/commit/${sha}`;
  if (await alreadyPosted(url)) {
    console.log(`Development log already contains ${sha.slice(0, 7)}; skipping.`);
    continue;
  }

  const embed = buildCommitEmbed({
    repository,
    branch,
    sha,
    url,
    message: commit?.commit?.message || pushed.message,
    authorName: commit?.commit?.author?.name || pushed.author?.name,
    authorLogin: commit?.author?.login || pushed.author?.username,
    timestamp: commit?.commit?.author?.date || pushed.timestamp,
    files: commit?.files || [],
    stats: commit?.stats || {},
  });
  await postMessage(embed);
  console.log(`Posted development log for ${sha.slice(0, 7)}.`);
}
