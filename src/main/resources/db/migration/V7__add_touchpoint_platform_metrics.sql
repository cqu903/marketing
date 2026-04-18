ALTER TABLE acquisition_touchpoints
  ADD COLUMN platform_spend DECIMAL(18,4) NULL AFTER geography,
  ADD COLUMN platform_impressions BIGINT NULL AFTER platform_spend,
  ADD COLUMN platform_clicks BIGINT NULL AFTER platform_impressions;
