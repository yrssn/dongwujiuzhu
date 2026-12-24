USE animal_rescue;

CREATE TABLE IF NOT EXISTS integration_config (
 id BIGINT PRIMARY KEY,
 config_json TEXT NOT NULL,
 version INT NOT NULL,
 updated_at VARCHAR(64),
 updated_by BIGINT
);
