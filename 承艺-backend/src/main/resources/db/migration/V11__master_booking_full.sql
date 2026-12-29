-- 传承人练习点评与预约完整业务约束

ALTER TABLE booking_slot
  ADD COLUMN updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP AFTER created_at,
  ADD CONSTRAINT chk_booking_slot_time CHECK (end_time > start_time),
  ADD CONSTRAINT chk_booking_slot_capacity CHECK (capacity BETWEEN 1 AND 100),
  ADD CONSTRAINT chk_booking_slot_booked CHECK (booked >= 0 AND booked <= capacity),
  ADD INDEX idx_master_date_time (master_user_id, slot_date, start_time, end_time);

ALTER TABLE booking
  ADD COLUMN confirmed_at DATETIME NULL AFTER updated_at,
  ADD COLUMN cancelled_at DATETIME NULL AFTER confirmed_at,
  ADD COLUMN completed_at DATETIME NULL AFTER cancelled_at,
  ADD COLUMN cancelled_by BIGINT NULL AFTER completed_at,
  ADD CONSTRAINT uk_booking_user_slot UNIQUE (user_id, slot_id),
  ADD CONSTRAINT chk_booking_status CHECK (status IN ('PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED'));

CREATE TABLE master_practice (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  work_id BIGINT NOT NULL,
  student_user_id BIGINT NOT NULL,
  course_id BIGINT NULL,
  assigned_master_id BIGINT NOT NULL,
  score INT NULL,
  review_comment TEXT NULL,
  reviewed_by BIGINT NULL,
  reviewed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_master_practice_work (work_id),
  INDEX idx_practice_master (assigned_master_id, reviewed_at),
  INDEX idx_practice_course (course_id),
  INDEX idx_practice_student (student_user_id, created_at),
  CONSTRAINT chk_practice_score CHECK (score IS NULL OR score BETWEEN 0 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学员练习分配与传承人工点评';
