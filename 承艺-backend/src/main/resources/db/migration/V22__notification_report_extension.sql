-- V22：站内通知与内容举报
CREATE TABLE notification (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  type VARCHAR(32) NOT NULL,
  title VARCHAR(120) NOT NULL,
  content TEXT NOT NULL,
  target_type VARCHAR(32) NULL,
  target_id BIGINT NULL,
  read_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_notification_user_created (user_id, created_at, id),
  INDEX idx_notification_user_unread (user_id, read_at, id),
  CONSTRAINT chk_notification_type CHECK (type IN ('SYSTEM', 'AUDIT', 'BOOKING', 'COMMENT', 'MASTER_REVIEW', 'REPORT')),
  CONSTRAINT chk_notification_target CHECK (
    (target_type IS NULL AND target_id IS NULL)
    OR (target_type IS NOT NULL AND target_id IS NOT NULL AND target_id > 0)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息通知';

CREATE TABLE content_report (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  reporter_id BIGINT NOT NULL,
  target_type VARCHAR(16) NOT NULL,
  target_id BIGINT NOT NULL,
  reason VARCHAR(50) NOT NULL,
  description VARCHAR(1000) NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  handle_remark VARCHAR(1000) NULL,
  handled_by BIGINT NULL,
  handled_at DATETIME NULL,
  pending_reporter_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_content_report_pending (pending_reporter_id, target_type, target_id),
  INDEX idx_content_report_reporter_created (reporter_id, created_at, id),
  INDEX idx_content_report_status_created (status, created_at, id),
  INDEX idx_content_report_target (target_type, target_id, created_at),
  CONSTRAINT chk_content_report_target CHECK (target_type IN ('ARCHIVE', 'WORK', 'COURSE', 'POST') AND target_id > 0),
  CONSTRAINT chk_content_report_status CHECK (status IN ('PENDING', 'RESOLVED', 'REJECTED')),
  CONSTRAINT chk_content_report_pending_guard CHECK (
    (status = 'PENDING' AND pending_reporter_id = reporter_id)
    OR (status IN ('RESOLVED', 'REJECTED') AND pending_reporter_id IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='内容举报与管理员处理记录';
