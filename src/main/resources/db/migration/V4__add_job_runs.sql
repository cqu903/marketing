CREATE TABLE job_runs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  job_name VARCHAR(128) NOT NULL,
  status VARCHAR(32) NOT NULL,
  processed_count BIGINT NOT NULL,
  details_json JSON NOT NULL,
  started_at DATETIME(6) NOT NULL,
  finished_at DATETIME(6) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE INDEX idx_job_runs_finished_at
  ON job_runs (finished_at);
