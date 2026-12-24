-- 现有数据库升级：只新增关联表，保留既有工单及配置。

CREATE TABLE IF NOT EXISTS rescue_group_member (
 order_id BIGINT PRIMARY KEY,
 group_id VARCHAR(36) NOT NULL,
 group_size INT NOT NULL
);
