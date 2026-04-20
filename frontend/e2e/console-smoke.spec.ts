import { expect, test } from '@playwright/test';

test('operator can open the console and review a recommendation', async ({ page }) => {
  await page.goto('http://127.0.0.1:8000/overview');
  await expect(page.getByText(/recommendations require review today/i)).toBeVisible();
  await page.getByRole('link', { name: 'Recommendations' }).click();
  await page.getByRole('button', { name: /review/i }).first().click();
  await expect(page.getByText(/Recommendation review/i)).toBeVisible();
});
