import { describe, expect, it, vi } from 'vitest';
import { fetchSummary } from '../../src/services/reports';

describe('reports service', () => {
  it('normalizes the summary response', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        json: async () => ({
          recommendations: 28,
          anomalies: 3,
          openAnomalies: 1,
          recentJobRuns: 10,
        }),
      }),
    );

    await expect(fetchSummary()).resolves.toEqual({
      recommendations: 28,
      anomalies: 3,
      openAnomalies: 1,
      recentJobRuns: 10,
    });
  });
});
