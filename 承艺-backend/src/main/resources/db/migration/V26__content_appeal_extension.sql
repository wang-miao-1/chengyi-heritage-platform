-- V26：内容审核申诉与复审
ALTER TABLE notification DROP CHECK chk_notification_type;
ALTER TABLE notification
  ADD CONSTRAINT chk_notification_type CHECK (
    type IN ('SYSTEM', 'AUDIT', 'BOOKING', 'COMMENT', 'MASTER_REVIEW', 'REPORT', 'APPEAL')
  );

CREATE TABLE content_appeal (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  appellant_id BIGINT NOT NULL,
  target_type VARCHAR(16) NOT NULL,
  target_id BIGINT NOT NULL,
  reason VARCHAR(2000) NOT NULL,
  evidence_urls TEXT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  handle_remark VARCHAR(1000) NULL,
  handled_by BIGINT NULL,
  handled_at DATETIME NULL,
  pending_appellant_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_content_appeal_pending (pending_appellant_id, target_type, target_id),
  INDEX idx_content_appeal_appellant_created (appellant_id, created_at, id),
  INDEX idx_content_appeal_status_created (status, created_at, id),
  INDEX idx_content_appeal_target (target_type, target_id, created_at),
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='内容审核申诉与复审记录';
