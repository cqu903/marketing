import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { message } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import RecommendationsPage from './index';

const {
  fetchRecommendations,
  fetchRecommendationFeedback,
  submitRecommendationFeedback,
  messageSuccessMock,
  messageErrorMock,
} = vi.hoisted(() => ({
  fetchRecommendations: vi.fn(),
  fetchRecommendationFeedback: vi.fn(),
  submitRecommendationFeedback: vi.fn(),
  messageSuccessMock: vi.fn(),
  messageErrorMock: vi.fn(),
}));

vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd');
  return {
    ...actual,
    message: {
      ...actual.message,
      success: messageSuccessMock,
      error: messageErrorMock,
    },
  };
});

vi.mock('../../services/recommendations', () => ({
  fetchRecommendations,
  fetchRecommendationFeedback,
  submitRecommendationFeedback,
}));

const queueFixture = {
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
    {
      recommendationId: 'rec-2',
      recommendationDate: '2026-04-19T09:00:00Z',
      status: 'accepted',
      confidenceScore: 0.88,
      channel: 'meta',
      keyword: 'mortgage quote',
      actionType: 'lower_bid',
      reasonCodes: ['cpa_risk'],
      riskNote: 'Guard conversion rate',
    },
  ],
  meta: {
    page: 0,
    size: 20,
    totalItems: 21,
    totalPages: 2,
    sortBy: 'recommendationDate',
    sortDirection: 'desc',
  },
};

const feedbackFixture = (recommendationId: string, notes: string) => ({
  recommendationId,
  items: [
    {
      decision: 'accept',
      reviewer: 'ava',
      reviewedAt: '2026-04-19T10:00:00Z',
      feedback: { notes },
    },
  ],
});

const createDeferred = <T,>() => {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((resolvePromise) => {
    resolve = resolvePromise;
  });
  return { promise, resolve };
};

beforeEach(() => {
  vi.clearAllMocks();
  fetchRecommendations.mockResolvedValue(queueFixture);
  fetchRecommendationFeedback.mockImplementation((recommendationId: string) =>
    Promise.resolve(feedbackFixture(recommendationId, `history for ${recommendationId}`)),
  );
  submitRecommendationFeedback.mockResolvedValue({
    recommendationId: 'rec-1',
    status: 'recorded',
  });
});

afterEach(() => {
  cleanup();
});

describe('RecommendationsPage', () => {
  it('maps queue request params and loads feedback history on drawer open', async () => {
    const user = userEvent.setup();
    render(<RecommendationsPage />);

    expect(await screen.findByText(/loan app/i)).toBeInTheDocument();
    expect(fetchRecommendations).toHaveBeenCalledWith({
      page: 0,
      size: 20,
      sortBy: 'recommendationDate',
      sortDirection: 'desc',
      status: null,
      channel: null,
      actionType: null,
      keyword: null,
    });

    await user.click(screen.getAllByRole('button', { name: /review/i })[0]);

    await waitFor(() => {
      expect(fetchRecommendationFeedback).toHaveBeenCalledWith('rec-1');
    });
    expect(await screen.findByText(/history for rec-1/i)).toBeInTheDocument();
  });

  it('submits feedback, refreshes history, reloads queue, and shows success toast', async () => {
    const user = userEvent.setup();
    render(<RecommendationsPage />);

    await user.click((await screen.findAllByRole('button', { name: /review/i }))[0]);
    await screen.findByText(/history for rec-1/i);

    await user.click(screen.getByRole('radio', { name: /accept/i }));
    await user.type(screen.getByLabelText(/reviewer/i), 'roy');
    await user.type(screen.getByLabelText(/notes/i), 'looks good');
    await user.click(screen.getByRole('button', { name: /submit feedback/i }));

    await waitFor(() => {
      expect(submitRecommendationFeedback).toHaveBeenCalledWith('rec-1', {
        decision: 'accept',
        reviewer: 'roy',
        feedback: { notes: 'looks good' },
      });
    });

    await waitFor(() => {
      expect(fetchRecommendationFeedback).toHaveBeenCalledTimes(2);
      expect(fetchRecommendations).toHaveBeenCalledTimes(2);
      expect(message.success).toHaveBeenCalledWith('Feedback submitted');
      expect(messageSuccessMock).toHaveBeenCalledWith('Feedback submitted');
    });
  });

  it('keeps form values when submit fails', async () => {
    const user = userEvent.setup();
    submitRecommendationFeedback.mockRejectedValueOnce(new Error('submit failed'));

    render(<RecommendationsPage />);

    await user.click((await screen.findAllByRole('button', { name: /review/i }))[0]);
    await screen.findByText(/history for rec-1/i);

    const reviewerInput = screen.getByLabelText(/reviewer/i);
    const notesInput = screen.getByLabelText(/notes/i);

    await user.type(reviewerInput, 'roy');
    await user.type(notesInput, 'keep this note');
    await user.click(screen.getByRole('button', { name: /submit feedback/i }));

    await waitFor(() => {
      expect(message.error).toHaveBeenCalledWith('Failed to submit recommendation feedback');
      expect(messageErrorMock).toHaveBeenCalledWith('Failed to submit recommendation feedback');
    });

    expect(reviewerInput).toHaveValue('roy');
    expect(notesInput).toHaveValue('keep this note');
  });

  it('keeps form values when post-submit history refresh fails', async () => {
    const user = userEvent.setup();
    fetchRecommendationFeedback
      .mockResolvedValueOnce(feedbackFixture('rec-1', 'history for rec-1'))
      .mockRejectedValueOnce(new Error('reload failed'));

    render(<RecommendationsPage />);

    await user.click((await screen.findAllByRole('button', { name: /review/i }))[0]);
    await screen.findByText(/history for rec-1/i);

    const reviewerInput = screen.getByLabelText(/reviewer/i);
    const notesInput = screen.getByLabelText(/notes/i);

    await user.type(reviewerInput, 'roy');
    await user.type(notesInput, 'persist on reload error');
    await user.click(screen.getByRole('button', { name: /submit feedback/i }));

    await waitFor(() => {
      expect(submitRecommendationFeedback).toHaveBeenCalledTimes(1);
      expect(message.error).toHaveBeenCalledWith('Failed to submit recommendation feedback');
      expect(messageErrorMock).toHaveBeenCalledWith('Failed to submit recommendation feedback');
    });

    expect(message.success).not.toHaveBeenCalled();
    expect(reviewerInput).toHaveValue('roy');
    expect(notesInput).toHaveValue('persist on reload error');
  });

  it('ignores stale feedback history responses after switching recommendations', async () => {
    const user = userEvent.setup();
    const rec1Deferred = createDeferred<ReturnType<typeof feedbackFixture>>();

    fetchRecommendationFeedback.mockImplementation((recommendationId: string) => {
      if (recommendationId === 'rec-1') {
        return rec1Deferred.promise;
      }
      return Promise.resolve(feedbackFixture('rec-2', 'latest rec-2 history'));
    });

    render(<RecommendationsPage />);

    const reviewButtons = await screen.findAllByRole('button', { name: /review/i });
    await user.click(reviewButtons[0]);
    await user.click(screen.getByLabelText(/^close$/i));
    await user.click(reviewButtons[1]);

    await waitFor(() => {
      expect(fetchRecommendationFeedback).toHaveBeenCalledWith('rec-1');
      expect(fetchRecommendationFeedback).toHaveBeenCalledWith('rec-2');
    });

    expect(await screen.findByText(/latest rec-2 history/i)).toBeInTheDocument();

    rec1Deferred.resolve(feedbackFixture('rec-1', 'stale rec-1 history'));

    await waitFor(() => {
      expect(screen.queryByText(/stale rec-1 history/i)).not.toBeInTheDocument();
    });
  });
});
