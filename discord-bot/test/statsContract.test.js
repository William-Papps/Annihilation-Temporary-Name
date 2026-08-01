import test from 'node:test';
import assert from 'node:assert/strict';

import {
  categoryLabel,
  statsCategories,
  normalizeStatsCategory,
  normalizeStatsPayload,
  STATS_SCHEMA_VERSION,
} from '../src/statsContract.js';

function payload(category = 'PUBLIC_GAME_STATS') {
  return {
    schemaVersion: STATS_SCHEMA_VERSION,
    uuid: '00000000-0000-0000-0000-000000000001',
    name: 'Example',
    category,
    stats: { gamesPlayed: 4 },
    recentGames: [],
  };
}

test('normalizes public and hosted category names', () => {
  assert.equal(normalizeStatsCategory('PUBLIC'), 'public');
  assert.equal(normalizeStatsCategory(' hosted '), 'hosted');
  assert.equal(categoryLabel('public'), 'Public');
  assert.equal(categoryLabel('hosted'), 'Hosted');
});

test('returns only the explicitly requested game category', () => {
  assert.deepEqual(statsCategories(), ['public']);
  assert.deepEqual(statsCategories('public'), ['public']);
  assert.deepEqual(statsCategories('hosted'), ['hosted']);
  assert.throws(() => statsCategories('both'), /public or hosted/);
});

test('accepts a versioned response for the requested category', () => {
  const response = normalizeStatsPayload(payload(), 'public');
  assert.equal(response.requestedCategory, 'public');
  assert.equal(response.stats.gamesPlayed, 4);
});

test('rejects cross-category or legacy responses', () => {
  assert.throws(
    () => normalizeStatsPayload(payload('HOSTED_GAME_STATS'), 'public'),
    /incompatible/,
  );
  assert.throws(
    () => normalizeStatsPayload({ ...payload(), schemaVersion: 1 }, 'public'),
    /incompatible/,
  );
});
