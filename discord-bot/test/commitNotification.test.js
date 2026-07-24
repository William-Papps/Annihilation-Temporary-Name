import test from 'node:test';
import assert from 'node:assert/strict';
import {
  buildCommitEmbed,
  plainLanguageChanges,
  summarizeChangedAreas,
} from '../src/devlog/commitNotification.js';

test('commit body is preferred as the plain-language explanation', () => {
  const result = plainLanguageChanges(
    'Add lobby selector\n\nPlayers can now choose waiting and running games.',
    ['src/main/java/example/Lobby.java'],
  );
  assert.equal(
    result,
    '- Players can now choose waiting and running games.',
  );
});

test('changed areas provide a useful fallback when a commit has no body', () => {
  const result = plainLanguageChanges('Add lobby selector', [
    'src/main/java/example/Lobby.java',
    'src/test/java/example/LobbyTest.java',
    'Architecture.md',
  ]);
  assert.match(result, /core Annihilation gameplay systems/);
  assert.match(result, /automated tests/);
  assert.match(result, /project documentation/);
});

test('area summaries do not duplicate one area for many files', () => {
  const areas = summarizeChangedAreas([
    'discord-bot/src/index.js',
    'discord-bot/src/config.js',
    '.github/workflows/discord-devlog.yml',
  ]);
  assert.deepEqual(areas, [{
    label: 'Discord integration',
    description: 'Updated Discord or repository automation.',
  }]);
});

test('commit embed includes a plain explanation and clickable commit', () => {
  const embed = buildCommitEmbed({
    repository: 'William-Papps/Annihilation-Temporary-Name',
    branch: 'codex/gameplay-systems',
    sha: '1234567890abcdef',
    url: 'https://github.com/William-Papps/Annihilation-Temporary-Name/commit/1234567890abcdef',
    message: 'Add development log\n\nAutomatically explains pushed commits.',
    authorName: 'William',
    timestamp: '2026-07-24T00:00:00Z',
    files: [{ filename: 'discord-bot/src/index.js', status: 'modified' }],
    stats: { additions: 10, deletions: 2, total: 12 },
  });

  assert.equal(embed.url, 'https://github.com/William-Papps/Annihilation-Temporary-Name/commit/1234567890abcdef');
  assert.match(embed.description, /Automatically explains pushed commits/);
  assert.equal(embed.fields[1].value, '`codex/gameplay-systems`');
  assert.match(embed.fields[2].value, /1234567/);
});
