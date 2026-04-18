ALTER TABLE recommendations
    ADD COLUMN external_recommendation_id VARCHAR(64) NULL AFTER id;

UPDATE recommendations
SET external_recommendation_id = UUID()
WHERE external_recommendation_id IS NULL;

ALTER TABLE recommendations
    MODIFY COLUMN external_recommendation_id VARCHAR(64) NOT NULL;

CREATE UNIQUE INDEX uk_recommendations_external_recommendation_id
    ON recommendations (external_recommendation_id);
