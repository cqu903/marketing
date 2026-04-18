export type AnomalyItem = {
  id: number;
  alertType: string;
  severity: string;
  status: string;
  channel: string;
  keywordId: string;
  summary: string;
  details: Record<string, unknown>;
  detectedAt: string;
};

export type AnomalyResponse = {
  items: AnomalyItem[];
};
