import { apiGet, apiPost } from './apiClient';
import type {
  RecommendationFeedbackItem,
  RecommendationResponse,
} from '../types/recommendations';

export const fetchRecommendations = (query: string) =>
  apiGet<RecommendationResponse>(`/recommendations${query}`);

export const fetchRecommendationFeedback = (recommendationId: string) =>
  apiGet<{ recommendationId: string; items: RecommendationFeedbackItem[] }>(
    `/recommendations/${recommendationId}/feedback`,
  );

export const submitRecommendationFeedback = (
  recommendationId: string,
  payload: {
    decision: string;
    reviewer?: string;
    feedback?: Record<string, unknown>;
  },
) =>
  apiPost<{ recommendationId: string; status: string }>(
    `/recommendations/${recommendationId}/feedback`,
    payload,
  );
