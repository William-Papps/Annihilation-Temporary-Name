import config from './config.js';

export async function fetchStats(player) {
  const url = `${config.statsApiBaseUrl}/stats?player=${encodeURIComponent(player)}`;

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
  if (response.status === 400 || response.status === 404) throw { code: 'NOT_FOUND' };
  if (!response.ok) throw { code: 'UNREACHABLE' };

  return response.json();
}
