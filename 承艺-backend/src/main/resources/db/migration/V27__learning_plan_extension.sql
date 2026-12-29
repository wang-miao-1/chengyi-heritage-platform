-- 课程周学习目标：完成章节数与学习时长均从真实学习记录实时统计
CREATE TABLE learning_plan (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  week_start DATE NOT NULL,
  target_chapters INT NOT NULL,
  target_minutes INT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
  cancelled_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_learning_plan_user_course_week (user_id, course_id, week_start),
  CONSTRAINT chk_learning_plan_targets CHECK (target_chapters > 0 AND target_minutes BETWEEN 1 AND 10080),
  CONSTRAINT chk_learning_plan_week_monday CHECK (WEEKDAY(week_start) = 0),
  CONSTRAINT chk_learning_plan_status CHECK (status IN ('ACTIVE', 'CANCELLED')),
  CONSTRAINT chk_learning_plan_cancelled_at CHECK (
    (status = 'ACTIVE' AND cancelled_at IS NULL)
    OR (status = 'CANCELLED' AND cancelled_at IS NOT NULL)
  ),
  INDEX idx_learning_plan_user_week (user_id, week_start, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
