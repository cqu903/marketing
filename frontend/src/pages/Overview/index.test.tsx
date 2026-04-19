import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { history } from '@umijs/max';
import OverviewPage from './index';

vi.mock('@umijs/max', () => ({
  history: {
    push: vi.fn(),
  },
}));

vi.mock('../../services/reports', () => ({
  fetchSummary: vi.fn().mockResolvedValue({
    recommendations: 28,
    anomalies: 3,
    openAnomalies: 1,
    recentJobRuns: 10,
  }),
}));

vi.mock('../../services/recommendations', () => ({
  fetchRecommendations: vi.fn().mockResolvedValue({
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
  }),
  fetchRecommendationFeedback: vi.fn(),
  submitRecommendationFeedback: vi.fn(),
}));

vi.mock('../../services/anomalies', () => ({
  fetchAnomalies: vi.fn().mockResolvedValue({
    items: [
      {
        id: 1,
        alertType: 'cpa_spike',
        severity: 'severe',
        status: 'open',
        channel: 'google',
        keywordId: 'kw-1',
        summary: 'CPA jumped 40%',
        details: { cpa: 4300 },
        detectedAt: '2026-04-19T07:00:00Z',
      },
    ],
  }),
}));

describe('OverviewPage', () => {
  it('renders hero metrics and quick navigation actions', async () => {
    render(<OverviewPage />);

    const user = userEvent.setup();

    expect(await screen.findByText(/28 recommendations/i)).toBeInTheDocument();
    const heroCta = screen.getByRole('button', {
      name: /view high-priority recommendations/i,
    });
    expect(heroCta).toBeInTheDocument();
    expect(screen.getByText(/CPA jumped 40%/i)).toBeInTheDocument();

    await user.click(heroCta);
    expect(history.push).toHaveBeenCalledWith('/recommendations?status=pending');
  });
});
