import { apiGet } from './apiClient';
import type { AnomalyQueryParams, AnomalyResponse } from '../types/anomalies';

const buildAnomalyQuery = (query?: AnomalyQueryParams) => {
  if (!query) {
    return '';
  }

  const searchParams = new URLSearchParams();
  const addParam = (key: string, value: string | null | undefined) => {
    if (value === null || value === undefined) {
      return;
    }

    const normalized = value.trim();
    if (!normalized) {
      return;
    }

    searchParams.set(key, normalized);
  };

  addParam('status', query.status);
  addParam('severity', query.severity);
  addParam('alertType', query.alertType);

  const serialized = searchParams.toString();
  return serialized ? `?${serialized}` : '';
};

export const fetchAnomalies = (query: string | AnomalyQueryParams = '') =>
  apiGet<AnomalyResponse>(`/anomalies${typeof query === 'string' ? query : buildAnomalyQuery(query)}`);
