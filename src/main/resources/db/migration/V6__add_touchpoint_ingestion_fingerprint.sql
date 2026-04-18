ALTER TABLE acquisition_touchpoints
  ADD COLUMN ingestion_fingerprint VARCHAR(512) NULL AFTER raw_payload_json;

UPDATE acquisition_touchpoints
SET ingestion_fingerprint = CONCAT_WS(
  '|',
  COALESCE(channel, ''),
  COALESCE(campaign_id, ''),
  COALESCE(ad_group_id, ''),
  COALESCE(keyword_id, ''),
  COALESCE(creative_id, ''),
  COALESCE(click_identifier, ''),
  COALESCE(attribution_token, ''),
  DATE_FORMAT(touch_time, '%Y-%m-%dT%H:%i:%s')
);

ALTER TABLE acquisition_touchpoints
  MODIFY COLUMN ingestion_fingerprint VARCHAR(512) NOT NULL,
  ADD UNIQUE KEY uk_touchpoints_ingestion_fingerprint (ingestion_fingerprint);
