import { render, screen, waitFor } from '@testing-library/react';
import { message } from 'antd';
import { beforeEach, describe, expect, it, vi } from 'vitest';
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
  vi.clearAllMocks();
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

describe('ReportsPage', () => {
  it('renders summary cards and derived breakdowns', async () => {
    render(<ReportsPage />);

    expect(await screen.findByText(/28/i)).toBeInTheDocument();
    expect(screen.getByText(/^generated$/)).toBeInTheDocument();
    expect(screen.getByText(/^resolved$/)).toBeInTheDocument();
  });

  it('shows an error message when report loading fails', async () => {
    fetchSummaryMock.mockRejectedValueOnce(new Error('summary failed'));

    render(<ReportsPage />);

    await waitFor(() => {
      expect(message.error).toHaveBeenCalledWith('Failed to load report data');
      expect(messageErrorMock).toHaveBeenCalledWith('Failed to load report data');
    });
  });
});
