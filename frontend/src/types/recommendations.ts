export type RecommendationItem = {
  recommendationId: string;
  recommendationDate: string;
  status: string;
  confidenceScore: number;
  channel: string;
  keyword: string;
  actionType: string;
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
    status: string | null;
    channel: string | null;
    actionType: string | null;
    keyword: string | null;
  };
};

export type RecommendationFeedbackItem = {
  decision: string;
  reviewer: string;
  reviewedAt: string;
  feedback: Record<string, unknown>;
};
