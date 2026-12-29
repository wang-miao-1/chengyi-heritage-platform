-- V22：站内通知与内容举报（PostgreSQL）
CREATE TABLE notification (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL,
  type VARCHAR(32) NOT NULL,
  title VARCHAR(120) NOT NULL,
  content TEXT NOT NULL,
  target_type VARCHAR(32),
  target_id BIGINT,
  read_at TIMESTAMP,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_notification_type CHECK (type IN ('SYSTEM', 'AUDIT', 'BOOKING', 'COMMENT', 'MASTER_REVIEW', 'REPORT')),
  CONSTRAINT chk_notification_target CHECK (
    (target_type IS NULL AND target_id IS NULL)
    OR (target_type IS NOT NULL AND target_id IS NOT NULL AND target_id > 0)
  )
);

CREATE INDEX idx_notification_user_created ON notification (user_id, created_at, id);
CREATE INDEX idx_notification_user_unread ON notification (user_id, read_at, id);

CREATE TABLE content_report (
  id BIGSERIAL PRIMARY KEY,
  reporter_id BIGINT NOT NULL,
  target_type VARCHAR(16) NOT NULL,
  target_id BIGINT NOT NULL,
  reason VARCHAR(50) NOT NULL,
  description VARCHAR(1000),
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  handle_remark VARCHAR(1000),
  handled_by BIGINT,
  handled_at TIMESTAMP,
  pending_reporter_id BIGINT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_content_report_pending UNIQUE (pending_reporter_id, target_type, target_id),
  CONSTRAINT chk_content_report_target CHECK (target_type IN ('ARCHIVE', 'WORK', 'COURSE', 'POST') AND target_id > 0),
  CONSTRAINT chk_content_report_status CHECK (status IN ('PENDING', 'RESOLVED', 'REJECTED')),
  CONSTRAINT chk_content_report_pending_guard CHECK (
    (status = 'PENDING' AND pending_reporter_id = reporter_id)
    OR (status IN ('RESOLVED', 'REJECTED') AND pending_reporter_id IS NULL)
  )
);

CREATE INDEX idx_content_report_reporter_created ON content_report (reporter_id, created_at, id);
CREATE INDEX idx_content_report_status_created ON content_report (status, created_at, id);
CREATE INDEX idx_content_report_target ON content_report (target_type, target_id, created_at);
