import { cleanup, render, screen, waitFor, within } from '@testing-library/react';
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
  messageWarningMock,
} = vi.hoisted(() => ({
  fetchRecommendations: vi.fn(),
  fetchRecommendationFeedback: vi.fn(),
  submitRecommendationFeedback: vi.fn(),
  messageSuccessMock: vi.fn(),
  messageErrorMock: vi.fn(),
  messageWarningMock: vi.fn(),
}));

vi.mock('antd', async () => {
  const actual = await vi.importActual<typeof import('antd')>('antd');
  return {
    ...actual,
    message: {
      ...actual.message,
      success: messageSuccessMock,
      error: messageErrorMock,
      warning: messageWarningMock,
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
      recommendationDate: '2026-04-19',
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
      recommendationDate: '2026-04-20',
      status: 'accepted',
      confidenceScore: 0.88,
      channel: 'google_play',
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
      feedback: { note: notes },
    },
  ],
});

const createDeferred = <T,>() => {
  let resolve!: (value: T) => void;
  let reject!: (reason?: unknown) => void;
  const promise = new Promise<T>((resolvePromise, rejectPromise) => {
    resolve = resolvePromise;
    reject = rejectPromise;
  });
  return { promise, resolve, reject };
};

beforeEach(() => {
  vi.resetAllMocks();
  window.history.pushState({}, '', '/recommendations');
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
  it('shows a friendly empty state when no recommendations match', async () => {
    fetchRecommendations.mockResolvedValueOnce({
      items: [],
      meta: {
        page: 0,
        size: 20,
        totalItems: 0,
        totalPages: 0,
        sortBy: 'recommendationDate',
        sortDirection: 'desc',
        status: null,
        channel: null,
        actionType: null,
        keyword: null,
      },
    });

    render(<RecommendationsPage />);

    expect(
      await screen.findByText(/No recommendations match the current filters/i),
    ).toBeInTheDocument();
  });

  it('maps initial query filters to backend request values', async () => {
    window.history.pushState({}, '', '/recommendations?channel=apple_search_ads&actionType=scale_app_bid');
    render(<RecommendationsPage />);

    await screen.findByText(/loan app/i);
    expect(fetchRecommendations).toHaveBeenCalledWith({
      page: 0,
      size: 20,
      sortBy: 'recommendationDate',
      sortDirection: 'desc',
      status: null,
      channel: 'apple_search_ads',
      actionType: 'scale_app_bid',
      keyword: null,
    });
    window.history.pushState({}, '', '/recommendations');
  });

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
    const drawer = screen.getByRole('dialog', { name: /review recommendation rec-1/i });
    expect(within(drawer).getByText(/watch cpa ceiling/i)).toBeInTheDocument();
    expect(within(drawer).getByText(/high_intent, funding_quality/i)).toBeInTheDocument();
    expect(await screen.findByText(/history for rec-1/i)).toBeInTheDocument();
    expect(within(drawer).getByText(/^google$/i)).toBeInTheDocument();
    expect(
      within(drawer).getByRole('row', { name: /recommendation date 2026-04-19/i }),
    ).toBeInTheDocument();
  });

  it('submits feedback, refreshes history, reloads queue, and shows success toast', async () => {
    const user = userEvent.setup();
    render(<RecommendationsPage />);

    await user.click((await screen.findAllByRole('button', { name: /review/i }))[0]);
    await screen.findByText(/history for rec-1/i);

    await user.click(screen.getByRole('radio', { name: /defer/i }));
    await user.type(screen.getByLabelText(/reviewer/i), 'roy');
    await user.type(screen.getByLabelText(/notes/i), 'looks good');
    await user.click(screen.getByRole('button', { name: /submit feedback/i }));

    await waitFor(() => {
      expect(submitRecommendationFeedback).toHaveBeenCalledWith('rec-1', {
        decision: 'defer',
        reviewer: 'roy',
        feedback: { note: 'looks good' },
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
      expect(message.success).toHaveBeenCalledWith('Feedback submitted');
      expect(message.warning).toHaveBeenCalledWith(
        'Feedback saved, but latest feedback history could not be refreshed',
      );
      expect(messageWarningMock).toHaveBeenCalledWith(
        'Feedback saved, but latest feedback history could not be refreshed',
      );
    });

    expect(message.error).not.toHaveBeenCalled();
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
    await user.click(screen.getByRole('button', { name: /close|关闭/i }));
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

  it('ignores stale rejected history requests after switching recommendations', async () => {
    const user = userEvent.setup();
    const rec1Deferred = createDeferred<ReturnType<typeof feedbackFixture>>();

    fetchRecommendationFeedback.mockImplementation((recommendationId: string) => {
      if (recommendationId === 'rec-1') {
        return rec1Deferred.promise;
      }
      return Promise.resolve(feedbackFixture('rec-2', 'active rec-2 history'));
    });

    render(<RecommendationsPage />);

    const reviewButtons = await screen.findAllByRole('button', { name: /review/i });
    await user.click(reviewButtons[0]);
    await user.click(screen.getByLabelText(/^close$/i));
    await user.click(reviewButtons[1]);

    expect(await screen.findByText(/active rec-2 history/i)).toBeInTheDocument();
    rec1Deferred.promise.catch(() => undefined);
    rec1Deferred.reject(new Error('stale rec-1 failed'));

    await waitFor(() => {
      expect(screen.getByText(/active rec-2 history/i)).toBeInTheDocument();
    });
    expect(message.error).not.toHaveBeenCalledWith('Failed to load recommendation feedback');
  });
});
