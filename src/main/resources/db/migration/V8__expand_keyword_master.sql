ALTER TABLE keyword_master
  ADD COLUMN normalized_keyword VARCHAR(512) NULL AFTER keyword_text,
  ADD COLUMN raw_keyword_text VARCHAR(512) NULL AFTER normalized_keyword,
  ADD COLUMN intent_type VARCHAR(64) NULL AFTER intent_category,
  ADD COLUMN theme VARCHAR(128) NULL AFTER intent_type,
  ADD COLUMN keyword_cluster VARCHAR(128) NULL AFTER theme,
  ADD COLUMN channel_applicability VARCHAR(64) NULL AFTER keyword_cluster,
  ADD COLUMN status VARCHAR(64) NOT NULL DEFAULT 'active' AFTER channel_applicability;

CREATE INDEX idx_keyword_master_normalized_keyword
  ON keyword_master (normalized_keyword);

CREATE INDEX idx_keyword_master_status
  ON keyword_master (status);
