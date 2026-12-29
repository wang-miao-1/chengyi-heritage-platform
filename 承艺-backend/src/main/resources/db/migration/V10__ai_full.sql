-- V10：AI 工坊全量任务、原子配额、上下文回放与数据库幂等约束

ALTER TABLE ai_task
    ADD COLUMN archive_id BIGINT DEFAULT NULL COMMENT '档案上下文 id' AFTER work_id,
    ADD COLUMN craft_type VARCHAR(40) DEFAULT NULL COMMENT '门类上下文' AFTER archive_id,
    ADD COLUMN input_sha256 CHAR(64) DEFAULT NULL COMMENT '输入文件内容摘要' AFTER input_url,
    ADD COLUMN quota_date DATE DEFAULT NULL COMMENT '配额预占日期' AFTER idempotency_key,
    ADD COLUMN quota_state VARCHAR(16) NOT NULL DEFAULT 'NONE' COMMENT 'NONE/RESERVED/CONSUMED/RELEASED' AFTER quota_date,
    ADD COLUMN retryable TINYINT NOT NULL DEFAULT 0 COMMENT '失败任务是否允许重试' AFTER quota_state;

CREATE TABLE ai_quota_daily (
    user_id BIGINT NOT NULL,
    quota_date DATE NOT NULL,
    success_count INT NOT NULL DEFAULT 0 COMMENT '当日成功任务数',
    reserved_count INT NOT NULL DEFAULT 0 COMMENT '执行中预占数，失败释放',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, quota_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 每日原子配额';

-- 历史普通索引可能已放入重复键：仅保留每组最新任务参与幂等，其余键置空。
UPDATE ai_task older
JOIN ai_task newer ON newer.idempotency_key = older.idempotency_key
                  AND newer.id > older.id
SET older.idempotency_key = NULL
WHERE older.idempotency_key IS NOT NULL;

ALTER TABLE ai_task
    ADD CONSTRAINT uk_ai_idempotency UNIQUE (idempotency_key),
    ADD KEY idx_ai_replay (task_type, status, prompt_version, input_sha256, archive_id),
    ADD KEY idx_ai_type_created (user_id, task_type, created_at);
