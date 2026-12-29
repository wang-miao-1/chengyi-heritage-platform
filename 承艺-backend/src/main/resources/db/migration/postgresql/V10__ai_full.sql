-- AI 工坊上下文、原子配额、回放与幂等约束。

ALTER TABLE ai_task
    ADD COLUMN archive_id BIGINT,
    ADD COLUMN craft_type VARCHAR(40),
    ADD COLUMN input_sha256 CHAR(64),
    ADD COLUMN quota_date DATE,
    ADD COLUMN quota_state VARCHAR(16) NOT NULL DEFAULT 'NONE',
    ADD COLUMN retryable BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE ai_quota_daily (
    user_id BIGINT NOT NULL,
    quota_date DATE NOT NULL,
    success_count INTEGER NOT NULL DEFAULT 0,
    reserved_count INTEGER NOT NULL DEFAULT 0,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, quota_date)
);
CREATE TRIGGER cy_ai_quota_daily_updated_at
    BEFORE UPDATE ON ai_quota_daily
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

UPDATE ai_task older
SET idempotency_key = NULL
FROM ai_task newer
WHERE newer.idempotency_key = older.idempotency_key
  AND newer.id > older.id
  AND older.idempotency_key IS NOT NULL;

ALTER TABLE ai_task
    ADD CONSTRAINT uk_ai_idempotency UNIQUE (idempotency_key);
CREATE INDEX idx_ai_replay ON ai_task (task_type, status, prompt_version, input_sha256, archive_id);
CREATE INDEX idx_ai_type_created ON ai_task (user_id, task_type, created_at);
