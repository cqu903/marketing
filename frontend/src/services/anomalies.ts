import { apiGet } from './apiClient';
import type { AnomalyResponse } from '../types/anomalies';

export const fetchAnomalies = (query: string) =>
  apiGet<AnomalyResponse>(`/anomalies${query}`);
