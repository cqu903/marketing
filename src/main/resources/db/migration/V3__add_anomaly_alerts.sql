CREATE TABLE anomaly_alerts (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  alert_type VARCHAR(64) NOT NULL,
  severity VARCHAR(32) NOT NULL,
  status VARCHAR(32) NOT NULL,
  channel VARCHAR(50),
  keyword_id VARCHAR(255),
  summary VARCHAR(255) NOT NULL,
  details_json JSON NOT NULL,
  detected_at DATETIME(6) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE INDEX idx_anomaly_alerts_status_detected_at
  ON anomaly_alerts (status, detected_at);
