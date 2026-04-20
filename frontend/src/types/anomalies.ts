export type AnomalyAlertType =
  | 'cpa_spike'
  | 'conversion_drop'
  | 'missing_market_signals'
  | string;

export type AnomalySeverity = 'high' | 'medium' | 'low' | string;

export type AnomalyStatus = 'open' | 'resolved' | string;

export type AnomalyItem = {
  id: number;
  alertType: AnomalyAlertType;
  severity: AnomalySeverity;
  status: AnomalyStatus;
  channel: string | null;
  keywordId: string | null;
  summary: string;
  details: Record<string, unknown>;
  detectedAt: string;
};

export type AnomalyResponse = {
  items: AnomalyItem[];
};

export type AnomalyQueryParams = {
  status?: AnomalyStatus | null;
  severity?: AnomalySeverity | null;
  alertType?: AnomalyAlertType | null;
};
