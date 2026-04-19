import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import RecommendationsPage from './index';

const {
  fetchRecommendations,
  fetchRecommendationFeedback,
  submitRecommendationFeedback,
} = vi.hoisted(() => ({
  fetchRecommendations: vi.fn().mockResolvedValue({
    items: [
      {
        recommendationId: 'rec-1',
        recommendationDate: '2026-04-19T08:00:00Z',
        status: 'generated',
        confidenceScore: 0.91,
        channel: 'google',
        keyword: 'loan app',
        actionType: 'raise_bid',
        reasonCodes: ['high_intent', 'funding_quality'],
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
  fetchRecommendationFeedback: vi.fn().mockResolvedValue({
    recommendationId: 'rec-1',
    items: [],
  }),
  submitRecommendationFeedback: vi.fn().mockResolvedValue({
    recommendationId: 'rec-1',
    status: 'recorded',
  }),
}));

vi.mock('../../services/recommendations', () => ({
  fetchRecommendations,
  fetchRecommendationFeedback,
  submitRecommendationFeedback,
}));

describe('RecommendationsPage', () => {
  it('opens the drawer and submits feedback', async () => {
    const user = userEvent.setup();
    render(<RecommendationsPage />);

    expect(await screen.findByText(/loan app/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /review/i }));
    expect(await screen.findByText(/watch cpa ceiling/i)).toBeInTheDocument();

    await user.click(screen.getByRole('radio', { name: /accept/i }));
    await user.type(screen.getByLabelText(/reviewer/i), 'roy');
    await user.click(screen.getByRole('button', { name: /submit feedback/i }));

    await waitFor(() => {
      expect(submitRecommendationFeedback).toHaveBeenCalledWith('rec-1', {
        decision: 'accept',
        reviewer: 'roy',
        feedback: { notes: '' },
      });
    });
  });
});
