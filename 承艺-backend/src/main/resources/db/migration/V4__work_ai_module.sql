-- V4__work_ai_module.sql —— 作品与 AI 点评模块
-- 作用：新增文件资源表，补齐 work 与 ai_task 字段，支撑上传、点评任务与审核

-- 文件资源：记录上传落盘信息，url 为对外访问地址
CREATE TABLE `file_asset` (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '文件主键',
    owner_id   BIGINT       DEFAULT NULL COMMENT '上传者 id',
    path       VARCHAR(255) NOT NULL COMMENT '本地相对路径',
    url        VARCHAR(255) NOT NULL COMMENT '对外访问地址',
    mime       VARCHAR(50)  NOT NULL COMMENT 'MIME 类型',
    size       BIGINT       NOT NULL COMMENT '字节数',
    sha256     CHAR(64)     NOT NULL COMMENT '内容摘要，用于去重与回放',
    is_public  TINYINT      NOT NULL DEFAULT 0 COMMENT '1 公开可读 / 0 仅归属者',
    created_at DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    KEY idx_file_owner (owner_id),
    KEY idx_file_sha (sha256)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件资源表';

-- 作品表补齐：文件 id、关联任务、审核信息、统计与软删除
ALTER TABLE `work`
    ADD COLUMN `image_file_id` BIGINT       DEFAULT NULL COMMENT '图片文件 id' AFTER `archive_id`,
    ADD COLUMN `ai_task_id`    BIGINT       DEFAULT NULL COMMENT '最近一次点评任务 id' AFTER `ai_advice`,
    ADD COLUMN `audit_remark`  VARCHAR(255) DEFAULT NULL COMMENT '审核意见' AFTER `status`,
    ADD COLUMN `reviewed_by`   BIGINT       DEFAULT NULL COMMENT '审核人 id' AFTER `audit_remark`,
    ADD COLUMN `like_count`    INT          NOT NULL DEFAULT 0 COMMENT '点赞数' AFTER `reviewed_by`,
    ADD COLUMN `view_count`    INT          NOT NULL DEFAULT 0 COMMENT '浏览数' AFTER `like_count`,
    ADD COLUMN `updated_at`    DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间' AFTER `created_at`,
    ADD COLUMN `deleted`       TINYINT      NOT NULL DEFAULT 0 COMMENT '软删除标记' AFTER `updated_at`,
    MODIFY COLUMN `image_url`  VARCHAR(512) NOT NULL COMMENT '作品图片地址';

CREATE INDEX idx_work_user ON `work` (`user_id`);
CREATE INDEX idx_work_status ON `work` (`status`);

-- 点评任务表补齐：关联作品、模型信息、结构化结果、耗时与幂等键
ALTER TABLE `ai_task`
    ADD COLUMN `work_id`         BIGINT       DEFAULT NULL COMMENT '关联作品 id' AFTER `user_id`,
    ADD COLUMN `provider`        VARCHAR(32)  DEFAULT NULL COMMENT '提供方：zhipu/local/replay' AFTER `task_type`,
    ADD COLUMN `model`           VARCHAR(64)  DEFAULT NULL COMMENT '模型名' AFTER `provider`,
    ADD COLUMN `request_json`    MEDIUMTEXT   DEFAULT NULL COMMENT '请求快照' AFTER `input_url`,
    ADD COLUMN `result_json`     MEDIUMTEXT   DEFAULT NULL COMMENT '结构化结果 JSON' AFTER `output_text`,
    ADD COLUMN `error_msg`       VARCHAR(500) DEFAULT NULL COMMENT '失败原因' AFTER `status`,
    ADD COLUMN `duration_ms`     INT          DEFAULT NULL COMMENT '耗时毫秒' AFTER `error_msg`,
    ADD COLUMN `tokens`          INT          DEFAULT NULL COMMENT '消耗 token 数' AFTER `duration_ms`,
    ADD COLUMN `retry_count`     INT          NOT NULL DEFAULT 0 COMMENT '重试次数' AFTER `tokens`,
    ADD COLUMN `idempotency_key` VARCHAR(128) DEFAULT NULL COMMENT '幂等键，10 分钟内复用' AFTER `retry_count`,
    ADD COLUMN `finished_at`     DATETIME     DEFAULT NULL COMMENT '完成时间' AFTER `created_at`,
    MODIFY COLUMN `status`       VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/SUCCESS/FAILED/CANCELED';

CREATE INDEX idx_ai_user ON `ai_task` (`user_id`, `created_at`);
CREATE INDEX idx_ai_idem ON `ai_task` (`idempotency_key`);
