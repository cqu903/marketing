import { apiGet, apiPost } from './apiClient';
import type {
  RecommendationFeedbackItem,
  RecommendationFeedbackPayload,
  RecommendationQueryParams,
  RecommendationResponse,
} from '../types/recommendations';

const buildRecommendationQuery = (query?: RecommendationQueryParams) => {
  if (!query) {
    return '';
  }

  const searchParams = new URLSearchParams();
  const addParam = (key: string, value: string | number | null | undefined) => {
    if (value === null || value === undefined) {
      return;
    }

    const normalized = String(value).trim();
    if (!normalized) {
      return;
    }
    searchParams.set(key, normalized);
  };

  addParam('page', query.page);
  addParam('size', query.size);
  addParam('sortBy', query.sortBy);
  addParam('sortDirection', query.sortDirection);
  addParam('status', query.status);
  addParam('channel', query.channel);
  addParam('actionType', query.actionType);
  addParam('keyword', query.keyword);

  const serialized = searchParams.toString();
  return serialized ? `?${serialized}` : '';
};

export const fetchRecommendations = (query: string | RecommendationQueryParams = '') =>
  apiGet<RecommendationResponse>(
    `/recommendations${typeof query === 'string' ? query : buildRecommendationQuery(query)}`,
  );

export const fetchRecommendationFeedback = (recommendationId: string) =>
  apiGet<{ recommendationId: string; items: RecommendationFeedbackItem[] }>(
    `/recommendations/${recommendationId}/feedback`,
  );

export const submitRecommendationFeedback = (
  recommendationId: string,
  payload: RecommendationFeedbackPayload,
) =>
  apiPost<{ recommendationId: string; status: string }>(
    `/recommendations/${recommendationId}/feedback`,
    payload,
  );
