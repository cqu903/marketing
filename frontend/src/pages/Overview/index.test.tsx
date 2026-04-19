import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { message } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import OverviewPage from './index';

const {
  historyPushMock,
  messageErrorMock,
  fetchSummaryMock,
  fetchRecommendationsMock,
  fetchAnomaliesMock,
} = vi.hoisted(() => ({
  historyPushMock: vi.fn(),
  messageErrorMock: vi.fn(),
  fetchSummaryMock: vi.fn(),
  fetchRecommendationsMock: vi.fn(),
  fetchAnomaliesMock: vi.fn(),
}));

vi.mock('@umijs/max', () => ({
  history: {
    push: historyPushMock,
  },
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

const summaryFixture = {
  recommendations: 28,
  anomalies: 3,
  openAnomalies: 1,
  recentJobRuns: 10,
};

const recommendationFixture = {
  items: [
    {
      recommendationId: 'rec-1',
      recommendationDate: '2026-04-19T08:00:00Z',
      status: 'pending',
      confidenceScore: 0.91,
      channel: 'google',
      keyword: 'loan app',
      actionType: 'increase_bid',
      reasonCodes: ['high_intent'],
      riskNote: 'Watch CPA ceiling',
    },
  ],
  meta: {
    page: 0,
    size: 20,
    totalItems: 1,
    totalPages: 1,
    sortBy: 'recommendationDate',
    sortDirection: 'desc',
  },
};

const anomalyFixture = {
  items: [
    {
      id: 1,
      alertType: 'cpa_spike',
      severity: 'SeVeRe',
      status: 'open',
      channel: 'google',
      keywordId: 'kw-1',
      summary: 'CPA jumped 40%',
      details: { cpa: 4300 },
      detectedAt: '2026-04-19T07:00:00Z',
    },
  ],
};

beforeEach(() => {
  vi.clearAllMocks();
  fetchSummaryMock.mockResolvedValue(summaryFixture);
  fetchRecommendationsMock.mockResolvedValue(recommendationFixture);
  fetchAnomaliesMock.mockResolvedValue(anomalyFixture);
});

afterEach(() => {
  cleanup();
});

describe('OverviewPage', () => {
  it('renders hero metrics and supports recommendation navigation actions', async () => {
    render(<OverviewPage />);

    const user = userEvent.setup();

    expect(
      await screen.findByText(/28 total recommendations tracked/i),
    ).toBeInTheDocument();
    expect(screen.getByText(/high confidence in preview/i)).toBeInTheDocument();
    expect(screen.getByText(/1 severe anomalies/i)).toBeInTheDocument();

    const heroCta = screen.getByRole('button', {
      name: /view high-priority recommendations/i,
    });
    const quickFilter = screen.getByRole('button', { name: /^google$/i });
    const rowAction = screen.getByRole('button', {
      name: /review recommendation/i,
    });

    expect(screen.getByText(/status pending/i)).toBeInTheDocument();

    await user.click(heroCta);
    await user.click(quickFilter);
    await user.click(rowAction);

    expect(historyPushMock).toHaveBeenNthCalledWith(
      1,
      '/recommendations?status=pending',
    );
    expect(historyPushMock).toHaveBeenNthCalledWith(
      2,
      '/recommendations?channel=google',
    );
    expect(historyPushMock).toHaveBeenNthCalledWith(
      3,
      '/recommendations?status=pending&keyword=loan%20app',
    );
  });

  it('shows an error message when overview loading fails', async () => {
    fetchSummaryMock.mockRejectedValue(new Error('summary failed'));

    render(<OverviewPage />);

    await waitFor(() => {
      expect(message.error).toHaveBeenCalledWith('Failed to load overview data');
      expect(messageErrorMock).toHaveBeenCalledWith('Failed to load overview data');
    });
    expect(
      screen.getByText(/overview data failed to load/i),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/please refresh and try again/i),
    ).toBeInTheDocument();
    expect(
      screen.queryByText(/total recommendations tracked/i),
    ).not.toBeInTheDocument();
  });
});
