-- V7（修复版）：全量模块建表
-- 2026-11-12 修复：去掉重复的 ALTER 语句（parent_id 已在 V3 建表时存在）
-- 注意：首次执行失败后已 Flyway repair，本脚本仅作为结构文档

-- ===== 1. archive 补字段 =====
ALTER TABLE archive ADD COLUMN tools_material TEXT NULL COMMENT '工具材料说明' AFTER history;
ALTER TABLE archive ADD COLUMN cover_video_url VARCHAR(512) NULL COMMENT '封面视频 URL' AFTER cover_url;
ALTER TABLE archive ADD COLUMN tags VARCHAR(255) NULL COMMENT '标签，逗号分隔' AFTER cover_video_url;

-- ===== 2. work 补字段 =====
ALTER TABLE work ADD COLUMN tag VARCHAR(32) NULL COMMENT 'ORIGINAL/AI/LEARNER' AFTER status;
ALTER TABLE work ADD COLUMN cover_url VARCHAR(512) NULL COMMENT '作品封面' AFTER tag;

-- ===== 3. user 补字段 =====
ALTER TABLE user ADD COLUMN phone_verified TINYINT NOT NULL DEFAULT 0 AFTER password;
ALTER TABLE user ADD COLUMN bio VARCHAR(500) NULL AFTER phone_verified;

-- ===== 4. 课程 =====
CREATE TABLE IF NOT EXISTS course (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(200) NOT NULL,
  intro VARCHAR(500) NULL,
  cover_url VARCHAR(512) NULL,
  craft_type VARCHAR(50) NOT NULL,
  teacher_id BIGINT NULL,
  difficulty VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
  status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
  view_count INT NOT NULL DEFAULT 0,
  like_count INT NOT NULL DEFAULT 0,
  deleted TINYINT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_craft (craft_type),
  INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS course_chapter (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  course_id BIGINT NOT NULL,
  title VARCHAR(200) NOT NULL,
  video_url VARCHAR(512) NULL,
  duration INT NULL,
  content TEXT NULL,
  seq INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_course (course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS learning_progress (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  chapter_id BIGINT NULL,
  last_position INT NOT NULL DEFAULT 0,
  completed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_course (user_id, course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ===== 5. 传承人申请 =====
CREATE TABLE IF NOT EXISTS master_application (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  real_name VARCHAR(50) NOT NULL,
  craft_type VARCHAR(50) NOT NULL,
  bio VARCHAR(1000) NULL,
  work_urls TEXT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  review_remark VARCHAR(500) NULL,
  reviewed_by BIGINT NULL,
  reviewed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user (user_id),
  INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ===== 6. 社区 =====
CREATE TABLE IF NOT EXISTS post (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  content TEXT NOT NULL,
  image_urls VARCHAR(1000) NULL,
  topic VARCHAR(100) NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
  like_count INT NOT NULL DEFAULT 0,
  comment_count INT NOT NULL DEFAULT 0,
  deleted TINYINT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user (user_id),
  INDEX idx_topic (topic),
  INDEX idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS comment (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  target_type VARCHAR(20) NOT NULL,
  target_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  parent_id BIGINT NULL,
  reply_to_user_id BIGINT NULL,
  content VARCHAR(1000) NOT NULL,
  like_count INT NOT NULL DEFAULT 0,
  deleted TINYINT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_target (target_type, target_id),
  INDEX idx_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ===== 7. 互动 =====
CREATE TABLE IF NOT EXISTS like_record (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  target_type VARCHAR(20) NOT NULL,
  target_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_target (user_id, target_type, target_id),
  INDEX idx_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS favorite_record (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  target_type VARCHAR(20) NOT NULL,
  target_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_target (user_id, target_type, target_id),
  INDEX idx_user (user_id, target_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ===== 8. 预约 =====
CREATE TABLE IF NOT EXISTS booking_slot (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  master_user_id BIGINT NOT NULL,
  slot_date DATE NOT NULL,
  start_time TIME NOT NULL,
  end_time TIME NOT NULL,
  capacity INT NOT NULL DEFAULT 1,
  booked INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_master (master_user_id),
  INDEX idx_date (slot_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS booking (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  slot_id BIGINT NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  remark VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_user (user_id),
  INDEX idx_slot (slot_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
