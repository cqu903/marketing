ALTER TABLE market_signals
  ADD COLUMN signal_type VARCHAR(64) NULL AFTER channel,
  ADD COLUMN signal_scope VARCHAR(64) NULL AFTER signal_type;

UPDATE market_signals
SET signal_type = 'keyword_trend_signal',
    signal_scope = 'keyword'
WHERE signal_type IS NULL
  OR signal_scope IS NULL;

ALTER TABLE market_signals
  MODIFY COLUMN signal_type VARCHAR(64) NOT NULL,
  MODIFY COLUMN signal_scope VARCHAR(64) NOT NULL;

CREATE INDEX idx_market_signals_type_date
  ON market_signals (signal_type, signal_date);
