export const STATS_SCHEMA_VERSION = 2;

const CATEGORIES = Object.freeze({
  public: 'PUBLIC_GAME_STATS',
  hosted: 'HOSTED_GAME_STATS',
});

export function normalizeStatsCategory(value = 'public') {
  const normalized = String(value).trim().toLowerCase();
  if (!(normalized in CATEGORIES)) {
    throw new TypeError('Stats category must be public or hosted.');
  }
  return normalized;
}

export function categoryLabel(value) {
  return normalizeStatsCategory(value) === 'public' ? 'Public' : 'Hosted';
}

export function statsCategories(value = 'both') {
  const normalized = String(value).trim().toLowerCase();
  if (normalized === 'both') {
    return ['public', 'hosted'];
  }
  return [normalizeStatsCategory(normalized)];
}

export function normalizeStatsPayload(payload, requestedCategory) {
  const category = normalizeStatsCategory(requestedCategory);
  const expectedCategory = CATEGORIES[category];
  if (!payload || payload.schemaVersion !== STATS_SCHEMA_VERSION
      || payload.category !== expectedCategory
      || typeof payload.uuid !== 'string'
      || typeof payload.name !== 'string'
      || !payload.stats
      || typeof payload.stats !== 'object'
      || !Array.isArray(payload.recentGames)) {
    throw new TypeError('The stats API returned an incompatible response.');
  }
  return {
    ...payload,
    requestedCategory: category,
    stats: { ...payload.stats },
    recentGames: [...payload.recentGames],
  };
}
