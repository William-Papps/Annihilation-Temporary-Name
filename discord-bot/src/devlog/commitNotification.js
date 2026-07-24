const DISCORD_DESCRIPTION_LIMIT = 4096;
const DISCORD_FIELD_LIMIT = 1024;

const areaRules = [
  {
    label: 'Discord integration',
    matches: path => path.startsWith('discord-bot/') || path.startsWith('.github/'),
    description: 'Updated Discord or repository automation.',
  },
  {
    label: 'Gameplay',
    matches: path =>
      path.startsWith('src/main/java/') &&
      !path.includes('/classes/') &&
      !path.includes('\\classes\\'),
    description: 'Updated core Annihilation gameplay systems.',
  },
  {
    label: 'Kits',
    matches: path =>
      path.includes('/classes/') ||
      path.includes('\\classes\\') ||
      path.startsWith('src/main/resources/classes/'),
    description: 'Updated class or kit behavior.',
  },
  {
    label: 'Maps',
    matches: path =>
      path.startsWith('src/main/resources/maps/') ||
      path.includes('/map/') ||
      path.includes('\\map\\'),
    description: 'Updated map data or map-management code.',
  },
  {
    label: 'Configuration',
    matches: path => path.startsWith('src/main/resources/'),
    description: 'Updated plugin configuration or player-facing menus.',
  },
  {
    label: 'Tests',
    matches: path => path.startsWith('src/test/'),
    description: 'Added or updated automated tests.',
  },
  {
    label: 'Documentation',
    matches: path => path.endsWith('.md'),
    description: 'Updated project documentation.',
  },
  {
    label: 'Build',
    matches: path =>
      path.endsWith('.gradle') ||
      path.endsWith('.gradle.kts') ||
      path === 'settings.gradle' ||
      path === 'settings.gradle.kts',
    description: 'Updated build or dependency configuration.',
  },
];

function truncate(value, limit) {
  const text = String(value ?? '').trim();
  if (text.length <= limit) return text;
  return `${text.slice(0, Math.max(0, limit - 3)).trimEnd()}...`;
}

function firstLine(message) {
  return String(message ?? '').split(/\r?\n/, 1)[0].trim();
}

function commitBody(message) {
  const lines = String(message ?? '').split(/\r?\n/);
  lines.shift();
  return lines.join('\n').trim();
}

function normalizeBody(body) {
  const lines = String(body ?? '')
    .split(/\r?\n/)
    .map(line => line.trim())
    .filter(Boolean)
    .slice(0, 12);
  if (!lines.length) return '';
  return lines
    .map(line => (/^[-*]\s/.test(line) ? line : `- ${line}`))
    .join('\n');
}

export function summarizeChangedAreas(files = []) {
  const paths = files
    .map(file => typeof file === 'string' ? file : file?.filename)
    .filter(Boolean);
  const areas = [];
  const matched = new Set();

  for (const rule of areaRules) {
    if (paths.some(path => rule.matches(path))) {
      areas.push({ label: rule.label, description: rule.description });
      for (const path of paths.filter(candidate => rule.matches(candidate))) {
        matched.add(path);
      }
    }
  }

  if (paths.some(path => !matched.has(path))) {
    areas.push({
      label: 'Project files',
      description: 'Updated supporting project files.',
    });
  }

  return areas;
}

export function plainLanguageChanges(message, files = []) {
  const body = normalizeBody(commitBody(message));
  if (body) return body;

  const areas = summarizeChangedAreas(files);
  if (!areas.length) return '- Updated the project.';
  return areas.map(area => `- ${area.description}`).join('\n');
}

function changedFilesField(files = []) {
  const entries = files
    .map(file => {
      if (typeof file === 'string') return file;
      if (!file?.filename) return null;
      const status = file.status ? `${file.status}: ` : '';
      return `${status}${file.filename}`;
    })
    .filter(Boolean);

  if (!entries.length) return 'File details were not available from GitHub.';

  const visible = entries.slice(0, 12).map(entry => `\`${entry}\``);
  if (entries.length > visible.length) {
    visible.push(`...and ${entries.length - visible.length} more`);
  }
  return truncate(visible.join('\n'), DISCORD_FIELD_LIMIT);
}

export function buildCommitEmbed({
  repository,
  branch,
  sha,
  url,
  message,
  authorName,
  authorLogin,
  timestamp,
  files = [],
  stats = {},
}) {
  const shortSha = String(sha ?? '').slice(0, 7) || 'unknown';
  const subject = firstLine(message) || `Commit ${shortSha}`;
  const author = authorName || authorLogin || 'Unknown author';
  const additions = Number(stats.additions ?? 0);
  const deletions = Number(stats.deletions ?? 0);
  const fileCount = files.length
    ? `${files.length} ${files.length === 1 ? 'file' : 'files'}`
    : 'File count unavailable';

  return {
    title: truncate(`Code update: ${subject}`, 256),
    url,
    color: 0x5865f2,
    description: truncate(
      `**What changed**\n${plainLanguageChanges(message, files)}`,
      DISCORD_DESCRIPTION_LIMIT,
    ),
    fields: [
      { name: 'Author', value: truncate(author, 256), inline: true },
      { name: 'Branch', value: truncate(`\`${branch || 'unknown'}\``, 256), inline: true },
      { name: 'Commit', value: url ? `[\`${shortSha}\`](${url})` : `\`${shortSha}\``, inline: true },
      {
        name: 'Change size',
        value: `${fileCount} • +${additions} / -${deletions}`,
        inline: false,
      },
      { name: 'Changed files', value: changedFilesField(files), inline: false },
    ],
    footer: {
      text: truncate(`${repository || 'Repository'} • Commit ${shortSha}`, 2048),
    },
    timestamp: timestamp ? new Date(timestamp).toISOString() : new Date().toISOString(),
  };
}

export function buildManualEmbed({ summary, commitUrl, author }) {
  return {
    title: 'Manual development update',
    url: commitUrl || undefined,
    color: 0x57f287,
    description: truncate(summary, DISCORD_DESCRIPTION_LIMIT),
    fields: commitUrl
      ? [{ name: 'Commit', value: `[Open commit on GitHub](${commitUrl})` }]
      : [],
    footer: { text: truncate(`Posted by ${author || 'an administrator'}`, 2048) },
    timestamp: new Date().toISOString(),
  };
}

export function buildTestEmbed({ repository, author }) {
  return {
    title: 'Development log test',
    color: 0xfee75c,
    description: 'The Annihilation development-log channel is configured correctly.',
    fields: [
      { name: 'Repository', value: repository || 'Not configured', inline: true },
      { name: 'Requested by', value: author || 'an administrator', inline: true },
    ],
    timestamp: new Date().toISOString(),
  };
}
