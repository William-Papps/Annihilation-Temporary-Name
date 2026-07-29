import config from './config.js';
import {
  normalizeStatsCategory,
  normalizeStatsPayload,
} from './statsContract.js';

export async function fetchStats(player, category = 'public') {
  const normalizedCategory = normalizeStatsCategory(category);
  const url = `${config.statsApiBaseUrl}/stats?player=${encodeURIComponent(player)}`
    + `&category=${encodeURIComponent(normalizedCategory)}`;

  let response;
  try {
    response = await fetch(url, {
      headers: { 'X-API-Key': config.statsApiKey },
      signal: AbortSignal.timeout(10_000),
    });
  } catch {
    throw { code: 'UNREACHABLE' };
  }

  if (response.status === 401) throw { code: 'UNAUTHORIZED' };
  if (response.status === 404) throw { code: 'NOT_FOUND' };
  if (response.status === 400) throw { code: 'INVALID_REQUEST' };
  if (!response.ok) throw { code: 'UNREACHABLE' };

  try {
    return normalizeStatsPayload(
      await response.json(),
      normalizedCategory,
    );
  } catch {
    throw { code: 'INCOMPATIBLE' };
  }
}
