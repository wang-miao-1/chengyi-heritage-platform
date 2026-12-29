-- 课程、传承人申请、社区互动与预约模块。

ALTER TABLE archive
    ADD COLUMN tools_material TEXT,
    ADD COLUMN cover_video_url VARCHAR(512),
    ADD COLUMN tags VARCHAR(255);

ALTER TABLE work
    ADD COLUMN tag VARCHAR(32),
    ADD COLUMN cover_url VARCHAR(512);

ALTER TABLE "user"
    ADD COLUMN phone_verified SMALLINT NOT NULL DEFAULT 0,
    ADD COLUMN bio VARCHAR(500);

CREATE TABLE course (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    intro VARCHAR(500),
    cover_url VARCHAR(512),
    craft_type VARCHAR(50) NOT NULL,
    teacher_id BIGINT,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'BEGINNER',
    status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
    view_count INTEGER NOT NULL DEFAULT 0,
    like_count INTEGER NOT NULL DEFAULT 0,
    deleted SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);
CREATE INDEX idx_course_craft ON course (craft_type);
CREATE INDEX idx_course_status ON course (status);
CREATE TRIGGER cy_course_updated_at
    BEFORE UPDATE ON course
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE TABLE course_chapter (
    id BIGSERIAL PRIMARY KEY,
    course_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    video_url VARCHAR(512),
    duration INTEGER,
    content TEXT,
    seq INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_course_chapter_course ON course_chapter (course_id);

CREATE TABLE learning_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    chapter_id BIGINT,
    last_position INTEGER NOT NULL DEFAULT 0,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT uk_user_course UNIQUE (user_id, course_id)
);
CREATE TRIGGER cy_learning_progress_updated_at
    BEFORE UPDATE ON learning_progress
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE TABLE master_application (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    real_name VARCHAR(50) NOT NULL,
    craft_type VARCHAR(50) NOT NULL,
    bio VARCHAR(1000),
    work_urls TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    review_remark VARCHAR(500),
    reviewed_by BIGINT,
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_master_application_user ON master_application (user_id);
CREATE INDEX idx_master_application_status ON master_application (status);

CREATE TABLE post (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    image_urls VARCHAR(1000),
    topic VARCHAR(100),
    status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
    like_count INTEGER NOT NULL DEFAULT 0,
    comment_count INTEGER NOT NULL DEFAULT 0,
    deleted SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_post_user ON post (user_id);
CREATE INDEX idx_post_topic ON post (topic);
CREATE INDEX idx_post_created ON post (created_at);

CREATE TABLE comment (
    id BIGSERIAL PRIMARY KEY,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    parent_id BIGINT,
    reply_to_user_id BIGINT,
    content VARCHAR(1000) NOT NULL,
    like_count INTEGER NOT NULL DEFAULT 0,
    deleted SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_comment_target ON comment (target_type, target_id);
CREATE INDEX idx_comment_parent ON comment (parent_id);

CREATE TABLE like_record (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_like_user_target UNIQUE (user_id, target_type, target_id)
);
CREATE INDEX idx_like_target ON like_record (target_type, target_id);

CREATE TABLE favorite_record (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_favorite_user_target UNIQUE (user_id, target_type, target_id)
);
CREATE INDEX idx_favorite_user ON favorite_record (user_id, target_type);

CREATE TABLE booking_slot (
    id BIGSERIAL PRIMARY KEY,
    master_user_id BIGINT NOT NULL,
    slot_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    capacity INTEGER NOT NULL DEFAULT 1,
    booked INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_booking_slot_master ON booking_slot (master_user_id);
CREATE INDEX idx_booking_slot_date ON booking_slot (slot_date);

CREATE TABLE booking (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    slot_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    remark VARCHAR(500),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);
CREATE INDEX idx_booking_user ON booking (user_id);
CREATE INDEX idx_booking_slot ON booking (slot_id);
CREATE TRIGGER cy_booking_updated_at
    BEFORE UPDATE ON booking
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();
