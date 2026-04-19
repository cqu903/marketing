export type RecommendationStatus =
  | 'generated'
  | 'accepted'
  | 'rejected'
  | 'implemented'
  | string;

export type RecommendationActionType =
  | 'raise_bid'
  | 'lower_bid'
  | 'pause_keyword'
  | string;

export type RecommendationItem = {
  recommendationId: string;
  recommendationDate: string;
  status: RecommendationStatus;
  confidenceScore: number;
  channel: string;
  keyword: string;
  actionType: RecommendationActionType;
  reasonCodes: string[];
  riskNote: string;
};

export type RecommendationResponse = {
  items: RecommendationItem[];
  meta: {
    page: number;
    size: number;
    totalItems: number;
    totalPages: number;
    sortBy: string;
    sortDirection: string;
    status: RecommendationStatus | null;
    channel: string | null;
    actionType: RecommendationActionType | null;
    keyword: string | null;
  };
};

export type RecommendationFeedbackItem = {
  decision: string;
  reviewer: string;
  reviewedAt: string;
  feedback: Record<string, unknown>;
};

export type RecommendationFeedbackPayload = {
  decision: string;
  reviewer?: string;
  feedback: {
    notes: string;
  };
};

export type RecommendationQueryParams = {
  page?: number;
  size?: number;
  sortBy?: string;
  sortDirection?: 'asc' | 'desc';
  status?: RecommendationStatus | null;
  channel?: string | null;
  actionType?: RecommendationActionType | null;
  keyword?: string | null;
};
