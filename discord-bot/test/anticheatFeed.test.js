import assert from 'node:assert/strict';
import { mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import test from 'node:test';
import {
  describeFinding,
  loadFeedConfig,
  makeEmbed,
} from '../src/anticheatFeed.js';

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

test('known checks are explained in plain language', () => {
  assert.deepEqual(describeFinding({
    check: 'grim_simulation',
    family: 'MOVEMENT',
  }), {
    title: 'Unusual movement',
    detail: 'Movement repeatedly differed from the server physics Grim expected.',
  });
  assert.equal(describeFinding({
    check: 'grim_fastbreak',
    family: 'MINING',
  }).title, 'Possible fast breaking');
  assert.equal(describeFinding({
    check: 'grim_reach',
    family: 'COMBAT',
  }).title, 'Possible extended reach');
});

test('embed shows only the useful player activity location and evidence', () => {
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

  assert.equal(json.title, 'MEDIUM | Possible extended reach');
  assert.match(json.description, /melee attack appeared to connect/);
  assert.deepEqual(json.fields.map(field => field.name), [
    'Who',
    'Where',
    'Evidence',
  ]);
  assert.match(json.fields[0].value, /Player\nRed \| Civilian \| Phase 1/);
  assert.match(json.fields[1].value, /Coastal\nX 1\.0 \| Y 64\.0 \| Z 2\.0/);
  assert.match(json.fields[2].value, /2 related flags \| score 8\.0\nPing 50 ms/);
  assert.match(json.footer.text, /Observation only - no automatic punishment/);
  assert.match(json.footer.text, /E-0000000000000001/);
  assert.doesNotMatch(
    JSON.stringify(json),
    /UUID|Engine|Trusted Actions|Grim Evidence/,
  );
});

test('administrative test alerts have a clear non-accusatory label', () => {
  const finding = describeFinding({
    check: 'bridge_test',
    family: 'MOVEMENT',
  });
  assert.equal(finding.title, 'Alert connection test');
  assert.match(finding.detail, /administrator tested/);
});
