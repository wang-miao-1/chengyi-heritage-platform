-- 章节级学习进度、学习笔记、章节练习与学习路径。

UPDATE learning_progress lp
SET chapter_id = c.first_chapter_id
FROM (
    SELECT course_id, MIN(id) AS first_chapter_id
    FROM course_chapter
    GROUP BY course_id
) c
WHERE c.course_id = lp.course_id
  AND lp.chapter_id IS NULL;

DELETE FROM learning_progress WHERE chapter_id IS NULL;
UPDATE learning_progress SET updated_at = created_at WHERE updated_at IS NULL;

ALTER TABLE learning_progress
    DROP CONSTRAINT uk_user_course,
    ALTER COLUMN chapter_id SET NOT NULL,
    ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN updated_at SET NOT NULL,
    ADD CONSTRAINT uk_user_course_chapter UNIQUE (user_id, course_id, chapter_id);
CREATE INDEX idx_course_chapter ON learning_progress (course_id, chapter_id);
CREATE INDEX idx_user_updated ON learning_progress (user_id, updated_at);

CREATE TABLE learning_note (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    chapter_id BIGINT NOT NULL,
    content VARCHAR(2000) NOT NULL,
    position INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_learning_note_user_chapter ON learning_note (user_id, chapter_id);
CREATE INDEX idx_learning_note_user_course ON learning_note (user_id, course_id);
CREATE TRIGGER cy_learning_note_updated_at
    BEFORE UPDATE ON learning_note
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE TABLE practice_submission (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    chapter_id BIGINT NOT NULL,
    image_url VARCHAR(512) NOT NULL,
    remark VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_practice_submission_user_chapter ON practice_submission (user_id, chapter_id);
CREATE INDEX idx_practice_submission_chapter ON practice_submission (chapter_id);

CREATE TABLE learning_path (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    description VARCHAR(1000),
    created_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_learning_path_created_by ON learning_path (created_by);
CREATE TRIGGER cy_learning_path_updated_at
    BEFORE UPDATE ON learning_path
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE TABLE learning_path_node (
    id BIGSERIAL PRIMARY KEY,
    path_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    prerequisite_id BIGINT,
    seq INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_path_seq ON learning_path_node (path_id, seq, id);
CREATE INDEX idx_prerequisite ON learning_path_node (prerequisite_id);
CREATE INDEX idx_learning_path_node_course ON learning_path_node (course_id);
CREATE TRIGGER cy_learning_path_node_updated_at
    BEFORE UPDATE ON learning_path_node
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();
