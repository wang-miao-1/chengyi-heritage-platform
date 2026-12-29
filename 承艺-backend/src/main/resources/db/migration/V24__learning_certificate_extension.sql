-- 每日学习打卡与课程结业证书
CREATE TABLE learning_check_in (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  chapter_id BIGINT NOT NULL,
  check_in_date DATE NOT NULL,
  duration_minutes INT NOT NULL,
  reflection VARCHAR(1000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_learning_checkin_user_course_date (user_id, course_id, check_in_date),
  CONSTRAINT chk_learning_checkin_duration CHECK (duration_minutes BETWEEN 1 AND 1440),
  INDEX idx_learning_checkin_user_date (user_id, check_in_date),
  INDEX idx_learning_checkin_user_chapter (user_id, course_id, chapter_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE course_certificate (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  certificate_no VARCHAR(64) NOT NULL,
  course_title VARCHAR(200) NOT NULL,
  learner_name VARCHAR(50) NOT NULL,
  issued_at DATETIME NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'VALID',
  UNIQUE KEY uk_course_certificate_no (certificate_no),
  UNIQUE KEY uk_course_certificate_user_course (user_id, course_id),
  CONSTRAINT chk_course_certificate_status CHECK (status IN ('VALID', 'REVOKED')),
  INDEX idx_course_certificate_user_issued (user_id, issued_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
