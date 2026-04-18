CREATE TABLE acquisition_touchpoints (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  channel VARCHAR(50) NOT NULL,
  campaign_id VARCHAR(255),
  ad_group_id VARCHAR(255),
  keyword_id VARCHAR(255),
  keyword_text_snapshot VARCHAR(512),
  click_identifier VARCHAR(512),
  user_id VARCHAR(255),
  application_id VARCHAR(255),
  touch_time DATETIME(6) NOT NULL,
  raw_payload_json JSON,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE INDEX idx_touchpoints_channel_touch_time
  ON acquisition_touchpoints (channel, touch_time);

CREATE TABLE funnel_events (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  event_type VARCHAR(64) NOT NULL,
  event_time DATETIME(6) NOT NULL,
  user_id VARCHAR(255),
  application_id VARCHAR(255),
  loan_id VARCHAR(255),
  payload_json JSON,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE INDEX idx_funnel_events_user_event_time
  ON funnel_events (user_id, event_time);

CREATE TABLE attribution_bridges (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  touchpoint_id BIGINT,
  funnel_event_id BIGINT,
  user_id VARCHAR(255),
  application_id VARCHAR(255),
  loan_id VARCHAR(255),
  platform_attribution_json JSON NOT NULL,
  internal_attribution_json JSON NOT NULL,
  resolved_at DATETIME(6) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_attribution_touchpoint
    FOREIGN KEY (touchpoint_id) REFERENCES acquisition_touchpoints(id),
  CONSTRAINT fk_attribution_funnel_event
    FOREIGN KEY (funnel_event_id) REFERENCES funnel_events(id)
);

CREATE INDEX idx_attribution_user_resolved_at
  ON attribution_bridges (user_id, resolved_at);

CREATE TABLE keyword_master (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  keyword_id VARCHAR(255) NOT NULL,
  keyword_text VARCHAR(512) NOT NULL,
  channel VARCHAR(50) NOT NULL,
  intent_category VARCHAR(64),
  metadata_json JSON,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  first_seen_at DATETIME(6),
  last_seen_at DATETIME(6),
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  UNIQUE KEY uk_keyword_master_keyword_id (keyword_id)
);

CREATE INDEX idx_keyword_master_channel
  ON keyword_master (channel);

CREATE TABLE market_signals (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  signal_date DATE NOT NULL,
  channel VARCHAR(50) NOT NULL,
  campaign_id VARCHAR(255),
  ad_group_id VARCHAR(255),
  keyword_id VARCHAR(255),
  spend DECIMAL(18,4) NOT NULL DEFAULT 0,
  impressions BIGINT NOT NULL DEFAULT 0,
  clicks BIGINT NOT NULL DEFAULT 0,
  click_through_rate DECIMAL(10,6),
  conversion_rate DECIMAL(10,6),
  average_cpc DECIMAL(18,6),
  metrics_json JSON,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE INDEX idx_market_signals_date_channel
  ON market_signals (signal_date, channel);

CREATE TABLE recommendations (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  recommendation_date DATE NOT NULL,
  channel VARCHAR(50) NOT NULL,
  keyword_id VARCHAR(255),
  action_type VARCHAR(64) NOT NULL,
  reason_codes_json JSON NOT NULL,
  recommendation_payload_json JSON NOT NULL,
  confidence_score DECIMAL(5,4),
  status VARCHAR(32) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE INDEX idx_recommendations_date_status
  ON recommendations (recommendation_date, status);

CREATE TABLE recommendation_feedback (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  recommendation_id BIGINT NOT NULL,
  reviewer VARCHAR(255),
  decision VARCHAR(64) NOT NULL,
  feedback_json JSON,
  reviewed_at DATETIME(6),
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_feedback_recommendation
    FOREIGN KEY (recommendation_id) REFERENCES recommendations(id)
);

CREATE INDEX idx_feedback_recommendation
  ON recommendation_feedback (recommendation_id);
