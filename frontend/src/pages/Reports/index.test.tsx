import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { message } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import ReportsPage from './index';

const {
  fetchSummaryMock,
  fetchRecommendationsMock,
  fetchAnomaliesMock,
  messageErrorMock,
} = vi.hoisted(() => ({
  fetchSummaryMock: vi.fn(),
  fetchRecommendationsMock: vi.fn(),
  fetchAnomaliesMock: vi.fn(),
  messageErrorMock: vi.fn(),
}));

vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd');
  return {
    ...actual,
    message: {
      ...actual.message,
      error: messageErrorMock,
    },
  };
});

vi.mock('../../services/reports', () => ({
  fetchSummary: fetchSummaryMock,
}));

vi.mock('../../services/recommendations', () => ({
  fetchRecommendations: fetchRecommendationsMock,
  fetchRecommendationFeedback: vi.fn(),
  submitRecommendationFeedback: vi.fn(),
}));

vi.mock('../../services/anomalies', () => ({
  fetchAnomalies: fetchAnomaliesMock,
}));

beforeEach(() => {
  fetchSummaryMock.mockReset();
  fetchRecommendationsMock.mockReset();
  fetchAnomaliesMock.mockReset();
  messageErrorMock.mockReset();
  fetchSummaryMock.mockResolvedValue({
    recommendations: 28,
    anomalies: 3,
    openAnomalies: 1,
    recentJobRuns: 10,
  });
  fetchRecommendationsMock.mockResolvedValue({
    items: [
      {
        recommendationId: 'rec-1',
        recommendationDate: '2026-04-19',
        status: 'generated',
        confidenceScore: 0.91,
        channel: 'google',
        keyword: 'loan app',
        actionType: 'raise_bid',
        reasonCodes: ['high_intent'],
        riskNote: 'Watch CPA ceiling',
      },
      {
        recommendationId: 'rec-2',
        recommendationDate: '2026-04-18',
        status: 'implemented',
        confidenceScore: 0.73,
        channel: 'meta',
        keyword: 'cash advance',
        actionType: 'pause_keyword',
        reasonCodes: ['cost_pressure'],
        riskNote: '',
      },
    ],
    meta: {
      page: 0,
      size: 20,
      totalItems: 2,
      totalPages: 1,
      sortBy: 'recommendationDate',
      sortDirection: 'desc',
      status: null,
      channel: null,
      actionType: null,
      keyword: null,
    },
  });
  fetchAnomaliesMock.mockResolvedValue({
    items: [
      {
        id: 1,
        alertType: 'cpa_spike',
        severity: 'high',
        status: 'open',
        channel: 'google',
        keywordId: 'kw-1',
        summary: 'CPA jumped 40%',
        details: {},
        detectedAt: '2026-04-19T07:00:00Z',
      },
      {
        id: 2,
        alertType: 'conversion_drop',
        severity: 'medium',
        status: 'resolved',
        channel: 'meta',
        keywordId: 'kw-2',
        summary: 'Conversions down 20%',
        details: {},
        detectedAt: '2026-04-19T06:00:00Z',
      },
    ],
  });
});

afterEach(() => {
  cleanup();
});

describe('ReportsPage', () => {
  it('aggregates recommendation breakdown across all pages', async () => {
    fetchRecommendationsMock.mockImplementation((query) => {
      if (query?.page === 0) {
        return Promise.resolve({
          items: [
            {
              recommendationId: 'rec-1',
              recommendationDate: '2026-04-19',
              status: 'generated',
              confidenceScore: 0.91,
              channel: 'google',
              keyword: 'loan app',
              actionType: 'raise_bid',
              reasonCodes: ['high_intent'],
              riskNote: 'Watch CPA ceiling',
            },
          ],
          meta: {
            page: 0,
            size: 200,
            totalItems: 3,
            totalPages: 2,
            sortBy: 'recommendationDate',
            sortDirection: 'desc',
            status: null,
            channel: null,
            actionType: null,
            keyword: null,
          },
        });
      }

      if (query?.page === 1) {
        return Promise.resolve({
          items: [
            {
              recommendationId: 'rec-2',
              recommendationDate: '2026-04-18',
              status: 'generated',
              confidenceScore: 0.73,
              channel: 'meta',
              keyword: 'cash advance',
              actionType: 'pause_keyword',
              reasonCodes: ['cost_pressure'],
              riskNote: '',
            },
            {
              recommendationId: 'rec-3',
              recommendationDate: '2026-04-17',
              status: 'implemented',
              confidenceScore: 0.67,
              channel: 'google',
              keyword: 'installment loan',
              actionType: 'watch',
              reasonCodes: ['volume_shift'],
              riskNote: '',
            },
          ],
          meta: {
            page: 1,
            size: 200,
            totalItems: 3,
            totalPages: 2,
            sortBy: 'recommendationDate',
            sortDirection: 'desc',
            status: null,
            channel: null,
            actionType: null,
            keyword: null,
          },
        });
      }

      throw new Error(`unexpected page ${query?.page}`);
    });

    render(<ReportsPage />);

    const generatedStatus = await screen.findByText(/^generated$/);
    const implementedStatus = await screen.findByText(/^implemented$/);

    expect(generatedStatus.closest('li')).toHaveTextContent('2');
    expect(implementedStatus.closest('li')).toHaveTextContent('1');
    expect(fetchRecommendationsMock).toHaveBeenCalledTimes(2);
    expect(fetchRecommendationsMock).toHaveBeenNthCalledWith(
      1,
      expect.objectContaining({
        page: 0,
        size: 200,
        sortBy: 'recommendationDate',
        sortDirection: 'desc',
      }),
    );
    expect(fetchRecommendationsMock).toHaveBeenNthCalledWith(
      2,
      expect.objectContaining({
        page: 1,
        size: 200,
        sortBy: 'recommendationDate',
        sortDirection: 'desc',
      }),
    );
  });

  it('shows partial data and an error toast when one report section fails', async () => {
    fetchSummaryMock.mockRejectedValueOnce(new Error('summary failed'));

    render(<ReportsPage />);

    expect(await screen.findByText('Report data may be incomplete')).toBeInTheDocument();
    expect(screen.getAllByText(/^generated$/)).not.toHaveLength(0);
    expect(screen.getAllByText(/^resolved$/)).not.toHaveLength(0);

    await waitFor(() => expect(message.error).toHaveBeenCalledWith('Failed to load report data'));
    expect(messageErrorMock).toHaveBeenCalledWith('Failed to load report data');
  });

  it('keeps page 0 recommendation breakdown when a later recommendation page fails', async () => {
    fetchRecommendationsMock.mockImplementation((query) => {
      if (query?.page === 0) {
        return Promise.resolve({
          items: [
            {
              recommendationId: 'rec-1',
              recommendationDate: '2026-04-19',
              status: 'generated',
              confidenceScore: 0.91,
              channel: 'google',
              keyword: 'loan app',
              actionType: 'raise_bid',
              reasonCodes: ['high_intent'],
              riskNote: 'Watch CPA ceiling',
            },
            {
              recommendationId: 'rec-2',
              recommendationDate: '2026-04-18',
              status: 'implemented',
              confidenceScore: 0.73,
              channel: 'meta',
              keyword: 'cash advance',
              actionType: 'pause_keyword',
              reasonCodes: ['cost_pressure'],
              riskNote: '',
            },
          ],
          meta: {
            page: 0,
            size: 200,
            totalItems: 4,
            totalPages: 2,
            sortBy: 'recommendationDate',
            sortDirection: 'desc',
            status: null,
            channel: null,
            actionType: null,
            keyword: null,
          },
        });
      }

      if (query?.page === 1) {
        return Promise.reject(new Error('recommendation page 1 failed'));
      }

      throw new Error(`unexpected page ${query?.page}`);
    });

    render(<ReportsPage />);

    const generatedStatus = await screen.findByText(/^generated$/);
    const implementedStatus = await screen.findByText(/^implemented$/);

    expect(generatedStatus.closest('li')).toHaveTextContent('1');
    expect(implementedStatus.closest('li')).toHaveTextContent('1');
    expect(await screen.findByText('Report data may be incomplete')).toBeInTheDocument();
    await waitFor(() => expect(message.error).toHaveBeenCalledWith('Failed to load report data'));
  });
});
