-- 与 database/01_schema.sql 保持一致（H2/演示环境使用）
CREATE TABLE IF NOT EXISTS user_account (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 username VARCHAR(40) NOT NULL UNIQUE,
 password_hash VARCHAR(100),
 name VARCHAR(40),
 phone VARCHAR(30),
 role VARCHAR(20),
 enabled TINYINT DEFAULT 1,
 area VARCHAR(100),
 skills VARCHAR(300),
 available TINYINT DEFAULT 1,
 application_status VARCHAR(20) DEFAULT 'NONE',
 application_note VARCHAR(500)
);
CREATE INDEX IF NOT EXISTS idx_user_role ON user_account (role);

CREATE TABLE IF NOT EXISTS rescue_order (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 reporter_id BIGINT,
 volunteer_id BIGINT,
 animal VARCHAR(30),
 quantity INT,
 description VARCHAR(1500),
 address VARCHAR(300),
 latitude DOUBLE,
 longitude DOUBLE,
 contact VARCHAR(60),
 photos VARCHAR(3000),
 priority VARCHAR(20) DEFAULT 'NORMAL',
 status VARCHAR(20) DEFAULT 'PENDING',
 result VARCHAR(1500),
 result_photos VARCHAR(3000),
 created_at VARCHAR(32),
 updated_at VARCHAR(32),
 version INT DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_order_status ON rescue_order (status);
CREATE INDEX IF NOT EXISTS idx_order_volunteer ON rescue_order (volunteer_id);
CREATE INDEX IF NOT EXISTS idx_order_reporter ON rescue_order (reporter_id);

CREATE TABLE IF NOT EXISTS order_event (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT,
 actor_id BIGINT,
 action VARCHAR(30),
 note VARCHAR(1500),
 created_at VARCHAR(32)
);
CREATE INDEX IF NOT EXISTS idx_event_order ON order_event (order_id);

CREATE TABLE IF NOT EXISTS notice (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT,
 order_id BIGINT,
 title VARCHAR(100),
 content VARCHAR(1000),
 is_read TINYINT DEFAULT 0,
 created_at VARCHAR(32)
);
CREATE INDEX IF NOT EXISTS idx_notice_user ON notice (user_id, is_read);

CREATE TABLE IF NOT EXISTS auth_session (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT,
 token_hash VARCHAR(64) NOT NULL UNIQUE,
 expires_at VARCHAR(32)
);

CREATE TABLE IF NOT EXISTS integration_config (
 id BIGINT PRIMARY KEY,
 config_json TEXT NOT NULL,
 version INT NOT NULL,
 updated_at VARCHAR(64),
 updated_by BIGINT
);

CREATE TABLE IF NOT EXISTS rescue_group_member (
 order_id BIGINT PRIMARY KEY,
 group_id VARCHAR(36) NOT NULL,
 group_size INT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_group ON rescue_group_member (group_id);
