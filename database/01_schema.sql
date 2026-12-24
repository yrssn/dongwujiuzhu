CREATE DATABASE IF NOT EXISTS animal_rescue CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE animal_rescue;

-- 列长度与后端接口校验上限一一对应（RescueService.text/required 的 max 参数）
CREATE TABLE IF NOT EXISTS user_account (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 username VARCHAR(40) NOT NULL UNIQUE COMMENT '账号，3-40位字母数字下划线',
 password_hash VARCHAR(100) COMMENT 'BCrypt散列，固定60位',
 name VARCHAR(40) COMMENT '姓名',
 phone VARCHAR(30) COMMENT '联系电话',
 role VARCHAR(20) COMMENT '角色：CITIZEN/VOLUNTEER/ADMIN',
 enabled TINYINT DEFAULT 1 COMMENT '1启用 0停用',
 area VARCHAR(100) COMMENT '服务区域',
 skills VARCHAR(300) COMMENT '救助技能',
 available TINYINT DEFAULT 1 COMMENT '1可接单 0暂停接单',
 application_status VARCHAR(20) DEFAULT 'NONE' COMMENT '志愿者申请状态',
 application_note VARCHAR(500) COMMENT '申请备注',
 INDEX idx_user_role (role)
);

CREATE TABLE IF NOT EXISTS rescue_order (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 reporter_id BIGINT COMMENT '上报人',
 volunteer_id BIGINT COMMENT '承接志愿者',
 animal VARCHAR(30) COMMENT '动物种类，≤30字',
 quantity INT COMMENT '数量1-100',
 description VARCHAR(1500) COMMENT '情况描述，≤1500字',
 address VARCHAR(300) COMMENT '地点，≤300字',
 latitude DOUBLE,
 longitude DOUBLE,
 contact VARCHAR(60) COMMENT '联系方式，≤60字',
 photos VARCHAR(3000) COMMENT '照片URL列表，JSON数组',
 priority VARCHAR(20) DEFAULT 'NORMAL' COMMENT 'NORMAL/URGENT/CRITICAL',
 status VARCHAR(20) DEFAULT 'PENDING' COMMENT '工单状态',
 result VARCHAR(1500) COMMENT '救助结果',
 result_photos VARCHAR(3000) COMMENT '结果照片URL列表',
 created_at VARCHAR(32) COMMENT 'ISO-8601时间字符串',
 updated_at VARCHAR(32),
 version INT DEFAULT 0 COMMENT '乐观锁版本号',
 INDEX idx_order_status (status),
 INDEX idx_order_volunteer (volunteer_id),
 INDEX idx_order_reporter (reporter_id)
);

CREATE TABLE IF NOT EXISTS order_event (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 order_id BIGINT COMMENT '所属工单',
 actor_id BIGINT COMMENT '操作人',
 action VARCHAR(30) COMMENT '动作：REPORT/APPROVE/CLAIM等',
 note VARCHAR(1500) COMMENT '备注，≤1500字',
 created_at VARCHAR(32),
 INDEX idx_event_order (order_id)
);

CREATE TABLE IF NOT EXISTS notice (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT COMMENT '接收用户',
 order_id BIGINT COMMENT '关联工单',
 title VARCHAR(100) COMMENT '标题',
 content VARCHAR(1000) COMMENT '内容',
 is_read TINYINT DEFAULT 0 COMMENT '0未读 1已读',
 created_at VARCHAR(32),
 INDEX idx_notice_user (user_id, is_read)
);

CREATE TABLE IF NOT EXISTS auth_session (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT,
 token_hash VARCHAR(64) NOT NULL UNIQUE COMMENT 'SHA-256十六进制，64位',
 expires_at VARCHAR(32) COMMENT 'ISO-8601过期时间'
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
 group_id VARCHAR(36) NOT NULL COMMENT '同批上报分组UUID',
 group_size INT NOT NULL,
 INDEX idx_group (group_id)
);
