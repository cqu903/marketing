ALTER TABLE market_signals
  ADD COLUMN snapshot_version VARCHAR(128) NULL AFTER average_cpc,
  ADD COLUMN window_start DATETIME(6) NULL AFTER snapshot_version,
  ADD COLUMN window_end DATETIME(6) NULL AFTER window_start;

CREATE INDEX idx_market_signals_snapshot_version
  ON market_signals (snapshot_version);
