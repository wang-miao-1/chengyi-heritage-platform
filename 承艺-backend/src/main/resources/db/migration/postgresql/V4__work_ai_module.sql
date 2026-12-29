-- 文件资源、作品审核与 AI 任务字段。

CREATE TABLE file_asset (
    id BIGSERIAL PRIMARY KEY,
    owner_id BIGINT,
    path VARCHAR(255) NOT NULL,
    url VARCHAR(255) NOT NULL,
    mime VARCHAR(50) NOT NULL,
    size BIGINT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    is_public SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_file_owner ON file_asset (owner_id);
CREATE INDEX idx_file_sha ON file_asset (sha256);

ALTER TABLE work
    ADD COLUMN image_file_id BIGINT,
    ADD COLUMN ai_task_id BIGINT,
    ADD COLUMN audit_remark VARCHAR(255),
    ADD COLUMN reviewed_by BIGINT,
    ADD COLUMN like_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN view_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN deleted SMALLINT NOT NULL DEFAULT 0,
    ALTER COLUMN image_url TYPE VARCHAR(512);

CREATE TRIGGER cy_work_updated_at
    BEFORE UPDATE ON work
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE INDEX idx_work_user ON work (user_id);
CREATE INDEX idx_work_status ON work (status);

ALTER TABLE ai_task
    ADD COLUMN work_id BIGINT,
    ADD COLUMN provider VARCHAR(32),
    ADD COLUMN model VARCHAR(64),
    ADD COLUMN request_json TEXT,
    ADD COLUMN result_json TEXT,
    ADD COLUMN error_msg VARCHAR(500),
    ADD COLUMN duration_ms INTEGER,
    ADD COLUMN tokens INTEGER,
    ADD COLUMN retry_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN idempotency_key VARCHAR(128),
    ADD COLUMN finished_at TIMESTAMP,
    ALTER COLUMN status TYPE VARCHAR(20),
    ALTER COLUMN status SET DEFAULT 'PENDING',
    ALTER COLUMN status SET NOT NULL;

CREATE INDEX idx_ai_user ON ai_task (user_id, created_at);
CREATE INDEX idx_ai_idem ON ai_task (idempotency_key);
