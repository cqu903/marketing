import { expect, test } from '@playwright/test';

test('operator can open the console and review a recommendation', async ({ page }) => {
  await page.goto('http://127.0.0.1:8000/overview');
  await expect(
    page.getByRole('heading', { name: /generated recommendations ready for review/i }),
  ).toBeVisible();
  await page.getByRole('link', { name: 'Recommendations' }).click();
  const reviewButton = page.getByRole('button', { name: /^review$/i }).first();
  await expect(reviewButton).toBeVisible();
  await reviewButton.click();
  await expect(page.getByRole('dialog', { name: /review recommendation/i })).toBeVisible();
});
