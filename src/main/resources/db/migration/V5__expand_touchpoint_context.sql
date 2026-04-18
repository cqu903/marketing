ALTER TABLE acquisition_touchpoints
  ADD COLUMN creative_id VARCHAR(255) NULL AFTER keyword_id,
  ADD COLUMN referrer VARCHAR(1024) NULL AFTER click_identifier,
  ADD COLUMN attribution_token VARCHAR(512) NULL AFTER referrer,
  ADD COLUMN device_platform VARCHAR(128) NULL AFTER attribution_token,
  ADD COLUMN geography VARCHAR(128) NULL AFTER device_platform;
