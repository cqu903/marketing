import { afterEach, describe, expect, it, vi } from 'vitest';
import { fetchSummary } from '../../src/services/reports';

describe('reports service', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('normalizes the summary response', async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => ({
        recommendations: 28,
        anomalies: 3,
        openAnomalies: 1,
        recentJobRuns: 10,
      }),
    });

    vi.stubGlobal('fetch', fetchMock);

    await expect(fetchSummary()).resolves.toEqual({
      recommendations: 28,
      anomalies: 3,
      openAnomalies: 1,
      recentJobRuns: 10,
    });

    expect(fetchMock).toHaveBeenCalledWith('/api/reports/summary', {
      headers: { Accept: 'application/json' },
    });
  });

  it('throws when the summary request is non-ok', async () => {
    const fetchMock = vi.fn().mockResolvedValue({
      ok: false,
      status: 503,
      json: async () => ({}),
    });

    vi.stubGlobal('fetch', fetchMock);

    await expect(fetchSummary()).rejects.toThrow(
      'GET /reports/summary failed with 503',
    );

    expect(fetchMock).toHaveBeenCalledWith('/api/reports/summary', {
      headers: { Accept: 'application/json' },
    });
  });
});
