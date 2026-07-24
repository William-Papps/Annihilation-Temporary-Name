import assert from 'node:assert/strict';
import { mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import { loadFeedConfig, makeEmbed } from '../src/anticheatFeed.js';

test('feed config prefers an environment secret without a tracked default', () => {
  const directory = mkdtempSync(join(tmpdir(), 'anni-ac-feed-'));
  const config = join(directory, 'config.yml');
  writeFileSync(config, [
    'discord:',
    '  enabled: true',
    '  feed:',
    '    host: 127.0.0.1',
    '    port: 9000',
    '    secret-file: feed-secret.key',
  ].join('\n'));

  const loaded = loadFeedConfig({
    ANNIHILATION_AC_FEED_KEY: 'environment-secret-0123456789012345',
    DISCORD_ANTICHEAT_CHANNEL_ID: '123456789012345678',
  }, config);

  assert.equal(loaded.enabled, true);
  assert.equal(loaded.url, 'http://127.0.0.1:9000');
  assert.equal(loaded.apiKey, 'environment-secret-0123456789012345');
  assert.equal(loaded.channelId, '123456789012345678');
});

test('feed config has no usable fixed secret when setup is incomplete', () => {
  const directory = mkdtempSync(join(tmpdir(), 'anni-ac-feed-'));
  const config = join(directory, 'config.yml');
  writeFileSync(config, [
    'discord:',
    '  enabled: true',
    '  feed:',
    '    host: 127.0.0.1',
    '    port: 9000',
    '    secret-file: feed-secret.key',
  ].join('\n'));

  const loaded = loadFeedConfig({}, config);
  assert.equal(loaded.enabled, true);
  assert.equal(loaded.apiKey, '');
});

test('embed uses the shared event ID and marks observation-only output', () => {
  const json = makeEmbed({
    eventId: 'E-0000000000000001',
    timestamp: '2026-07-24T00:00:00Z',
    player: 'Player',
    uuid: '00000000-0000-0000-0000-000000000001',
    check: 'Grim Reach',
    engine: 'GrimAC',
    engineVersion: '2.3.73',
    family: 'COMBAT',
    severity: 'MEDIUM',
    confidence: 0.5,
    violationLevel: 8,
    evidenceCount: 2,
    additionalTriggers: 0,
    class: 'civilian',
    team: 'RED',
    phase: 'PHASE_1',
    match: 'match-1',
    map: 'coastal',
    world: 'minecraft:overworld',
    x: 1,
    y: 64,
    z: 2,
    pingMillis: 50,
    tickMillis: 50,
    trustedActions: '[]',
    verbose: '3.5 blocks',
    explanation: 'Detection-only evidence.',
  }).toJSON();

  assert.match(json.description, /OBSERVE ONLY/);
  assert.ok(json.fields.some(field =>
    field.name === 'Event ID'
      && field.value.includes('E-0000000000000001')));
  assert.ok(json.fields.some(field =>
    field.name === 'Engine' && field.value.includes('2.3.73')));
  assert.match(json.footer.text, /Map: coastal/);
});
