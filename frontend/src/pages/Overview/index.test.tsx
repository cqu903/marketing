import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import OverviewPage from './index';

describe('overview shell', () => {
  it('renders the hero action card', async () => {
    render(
      <MemoryRouter>
        <OverviewPage />
      </MemoryRouter>,
    );

    expect(
      await screen.findByRole('heading', {
        name: /recommendations require review today/i,
      }),
    ).toBeInTheDocument();
  });
});
