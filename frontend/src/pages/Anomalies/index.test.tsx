import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import AnomaliesPage from './index';

const { fetchAnomalies } = vi.hoisted(() => ({
  fetchAnomalies: vi.fn(),
}));

vi.mock('../../services/anomalies', () => ({
  fetchAnomalies,
}));

const anomalyFixture = {
  items: [
    {
      id: 1,
      alertType: 'cpa_spike',
      severity: 'high',
      status: 'open',
      channel: 'google',
      keywordId: 'kw-1',
      summary: 'CPA jumped 40%',
      details: { previousCpa: 3000, currentCpa: 4200 },
      detectedAt: '2026-04-19T07:00:00Z',
    },
  ],
};

beforeEach(() => {
  vi.clearAllMocks();
  fetchAnomalies.mockResolvedValue(anomalyFixture);
  window.history.pushState({}, '', '/anomalies');
});

describe('AnomaliesPage', () => {
  it('renders the anomaly table and opens the detail drawer', async () => {
    const user = userEvent.setup();
    render(<AnomaliesPage />);

    expect(await screen.findByText(/CPA jumped 40%/i)).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /inspect/i }));
    expect(await screen.findByText(/previousCpa/i)).toBeInTheDocument();
  });

  it('maps URL filters to supported backend anomaly query params only', async () => {
    window.history.pushState(
      {},
      '',
      '/anomalies?status=open&severity=high&alertType=cpa_spike&channel=google&keyword=kw-1',
    );

    render(<AnomaliesPage />);

    await screen.findAllByRole('button', { name: /inspect/i });
    expect(fetchAnomalies).toHaveBeenCalled();
    expect(fetchAnomalies).toHaveBeenCalledWith({
      status: 'open',
      severity: 'high',
      alertType: 'cpa_spike',
    });
  });
});
