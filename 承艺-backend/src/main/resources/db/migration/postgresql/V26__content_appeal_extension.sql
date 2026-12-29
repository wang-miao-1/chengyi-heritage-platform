-- V26：内容审核申诉与复审（PostgreSQL）
ALTER TABLE notification DROP CONSTRAINT chk_notification_type;
ALTER TABLE notification
  ADD CONSTRAINT chk_notification_type CHECK (
    type IN ('SYSTEM', 'AUDIT', 'BOOKING', 'COMMENT', 'MASTER_REVIEW', 'REPORT', 'APPEAL')
  );

CREATE TABLE content_appeal (
  id BIGSERIAL PRIMARY KEY,
  appellant_id BIGINT NOT NULL,
  target_type VARCHAR(16) NOT NULL,
  target_id BIGINT NOT NULL,
  reason VARCHAR(2000) NOT NULL,
  evidence_urls TEXT,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  handle_remark VARCHAR(1000),
  handled_by BIGINT,
  handled_at TIMESTAMP,
  pending_appellant_id BIGINT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_content_appeal_pending UNIQUE (pending_appellant_id, target_type, target_id),
  CONSTRAINT chk_content_appeal_target CHECK (
    appellant_id > 0 AND target_type IN ('ARCHIVE', 'WORK', 'COURSE') AND target_id > 0
  ),
  CONSTRAINT chk_content_appeal_status CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
  CONSTRAINT chk_content_appeal_pending_guard CHECK (
    (status = 'PENDING' AND pending_appellant_id = appellant_id)
    OR (status IN ('ACCEPTED', 'REJECTED') AND pending_appellant_id IS NULL)
  ),
  CONSTRAINT chk_content_appeal_handled_fields CHECK (
    (status = 'PENDING' AND handle_remark IS NULL AND handled_by IS NULL AND handled_at IS NULL)
    OR (status IN ('ACCEPTED', 'REJECTED') AND handle_remark IS NOT NULL
      AND handled_by IS NOT NULL AND handled_by > 0 AND handled_at IS NOT NULL)
  )
);

CREATE INDEX idx_content_appeal_appellant_created ON content_appeal (appellant_id, created_at, id);
CREATE INDEX idx_content_appeal_status_created ON content_appeal (status, created_at, id);
CREATE INDEX idx_content_appeal_target ON content_appeal (target_type, target_id, created_at);
