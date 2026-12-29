-- 在线学习：章节级进度、学习笔记、章节练习与学习路径

-- 原表一门课程只有一条进度。先把旧的课程级记录落到该课程首章，再建立章节级唯一约束。
UPDATE learning_progress lp
JOIN (
  SELECT course_id, MIN(id) AS first_chapter_id
  FROM course_chapter
  GROUP BY course_id
) c ON c.course_id = lp.course_id
SET lp.chapter_id = c.first_chapter_id
WHERE lp.chapter_id IS NULL;

-- 没有章节的旧课程不存在可对应的播放位置，移除这类无法迁移的占位记录。
DELETE FROM learning_progress WHERE chapter_id IS NULL;

UPDATE learning_progress SET updated_at = created_at WHERE updated_at IS NULL;

ALTER TABLE learning_progress
  DROP INDEX uk_user_course,
  MODIFY COLUMN chapter_id BIGINT NOT NULL,
  MODIFY COLUMN updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  ADD UNIQUE KEY uk_user_course_chapter (user_id, course_id, chapter_id),
  ADD INDEX idx_course_chapter (course_id, chapter_id),
  ADD INDEX idx_user_updated (user_id, updated_at);

CREATE TABLE learning_note (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  chapter_id BIGINT NOT NULL,
  content VARCHAR(2000) NOT NULL,
  position INT NOT NULL DEFAULT 0 COMMENT '视频位置（秒）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_user_chapter (user_id, chapter_id),
  INDEX idx_user_course (user_id, course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE practice_submission (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  chapter_id BIGINT NOT NULL,
  image_url VARCHAR(512) NOT NULL,
  remark VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user_chapter (user_id, chapter_id),
  INDEX idx_chapter (chapter_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE learning_path (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(100) NOT NULL,
  description VARCHAR(1000) NULL,
  created_by BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_created_by (created_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE learning_path_node (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  path_id BIGINT NOT NULL,
  course_id BIGINT NOT NULL,
  title VARCHAR(100) NOT NULL,
  description VARCHAR(500) NULL,
  prerequisite_id BIGINT NULL COMMENT '同一路径内的前置节点',
  seq INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_path_seq (path_id, seq, id),
  INDEX idx_prerequisite (prerequisite_id),
  INDEX idx_course (course_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
