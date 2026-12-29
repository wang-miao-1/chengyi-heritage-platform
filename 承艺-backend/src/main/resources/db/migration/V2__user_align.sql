-- V2__user_align.sql —— 用户表对齐开发文档 v3
-- 作用：补齐账号状态与更新时间字段，并为角色、状态建索引，支撑 RBAC 与停用逻辑

ALTER TABLE `user`
    ADD COLUMN `status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '账号状态：ACTIVE/DISABLED' AFTER `avatar_url`,
    ADD COLUMN `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间' AFTER `created_at`;

CREATE INDEX idx_user_role ON `user` (`role`);
CREATE INDEX idx_user_status ON `user` (`status`);
