-- 每日学习打卡与课程结业证书
CREATE TABLE learning_check_in (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    chapter_id BIGINT NOT NULL,
    check_in_date DATE NOT NULL,
    duration_minutes INTEGER NOT NULL,
    reflection VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_learning_checkin_user_course_date UNIQUE (user_id, course_id, check_in_date),
    CONSTRAINT chk_learning_checkin_duration CHECK (duration_minutes BETWEEN 1 AND 1440)
);
CREATE INDEX idx_learning_checkin_user_date ON learning_check_in (user_id, check_in_date);
CREATE INDEX idx_learning_checkin_user_chapter ON learning_check_in (user_id, course_id, chapter_id);
CREATE TRIGGER cy_learning_check_in_updated_at
    BEFORE UPDATE ON learning_check_in
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE TABLE course_certificate (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    certificate_no VARCHAR(64) NOT NULL,
    course_title VARCHAR(200) NOT NULL,
    learner_name VARCHAR(50) NOT NULL,
    issued_at TIMESTAMP NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'VALID',
    CONSTRAINT uk_course_certificate_no UNIQUE (certificate_no),
    CONSTRAINT uk_course_certificate_user_course UNIQUE (user_id, course_id),
    CONSTRAINT chk_course_certificate_status CHECK (status IN ('VALID', 'REVOKED'))
);
CREATE INDEX idx_course_certificate_user_issued ON course_certificate (user_id, issued_at);
