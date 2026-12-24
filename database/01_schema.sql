CREATE DATABASE IF NOT EXISTS animal_rescue CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE animal_rescue;
CREATE TABLE IF NOT EXISTS user_account (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 username VARCHAR(128) NOT NULL UNIQUE,
 password_hash VARCHAR(4000),
 name VARCHAR(4000),
 phone VARCHAR(4000),
 role VARCHAR(4000),
 enabled INT,
 area VARCHAR(4000),
 skills VARCHAR(4000),
 available INT,
 application_status VARCHAR(4000),
 application_note VARCHAR(4000)
);
CREATE TABLE IF NOT EXISTS rescue_order (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 reporter_id BIGINT,
 volunteer_id BIGINT,
 animal VARCHAR(4000),
 quantity INT,
 description VARCHAR(4000),
 address VARCHAR(4000),
 latitude DOUBLE,
 longitude DOUBLE,
 contact VARCHAR(4000),
 photos VARCHAR(4000),
 priority VARCHAR(4000),
 status VARCHAR(4000),
 result VARCHAR(4000),
 result_photos VARCHAR(4000),
 created_at VARCHAR(4000),
 updated_at VARCHAR(4000),
 version INT
);
CREATE TABLE IF NOT EXISTS order_event (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT,
 actor_id BIGINT,
 action VARCHAR(4000),
 note VARCHAR(4000),
 created_at VARCHAR(4000)
);
CREATE TABLE IF NOT EXISTS notice (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT,
 order_id BIGINT,
 title VARCHAR(4000),
 content VARCHAR(4000),
 is_read INT,
 created_at VARCHAR(4000)
);
CREATE TABLE IF NOT EXISTS auth_session (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT,
 token_hash VARCHAR(128) NOT NULL UNIQUE,
 expires_at VARCHAR(4000)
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
