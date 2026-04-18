import { apiGet } from './apiClient';
import type { SummaryMetrics } from '../types/reports';

export const fetchSummary = () => apiGet<SummaryMetrics>('/reports/summary');
