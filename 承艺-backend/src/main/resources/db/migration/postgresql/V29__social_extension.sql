-- V29：社交扩展功能——关注、私信、积分勋章、问答社区、作品打赏、非遗文化日历（PostgreSQL 版）

-- ============ 1. 关注系统 ============
CREATE TABLE follow_record (
    id BIGSERIAL PRIMARY KEY,
    follower_id BIGINT NOT NULL,
    following_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (follower_id, following_id),
    CONSTRAINT fk_follow_follower FOREIGN KEY (follower_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_follow_following FOREIGN KEY (following_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT chk_follow_self CHECK (follower_id <> following_id)
);
CREATE INDEX idx_follow_following ON follow_record (following_id, id);

-- ============ 2. 私信系统 ============
CREATE TABLE private_message (
    id BIGSERIAL PRIMARY KEY,
    sender_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,
    content VARCHAR(2000) NOT NULL,
    is_read SMALLINT NOT NULL DEFAULT 0,
    sender_deleted SMALLINT NOT NULL DEFAULT 0,
    receiver_deleted SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pm_sender FOREIGN KEY (sender_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_pm_receiver FOREIGN KEY (receiver_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT chk_pm_content CHECK (char_length(btrim(content)) BETWEEN 1 AND 2000)
);
CREATE INDEX idx_pm_receiver ON private_message (receiver_id, is_read, id);
CREATE INDEX idx_pm_sender ON private_message (sender_id, id);
CREATE INDEX idx_pm_conversation ON private_message (sender_id, receiver_id, id);

-- ============ 3. 积分与勋章系统 ============
CREATE TABLE user_point_log (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    points INTEGER NOT NULL,
    reason VARCHAR(200) NOT NULL,
    source_type VARCHAR(32),
    source_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_point_log_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT chk_point_log_points CHECK (points <> 0),
    CONSTRAINT chk_point_log_reason CHECK (char_length(btrim(reason)) BETWEEN 1 AND 200)
);
CREATE INDEX idx_point_log_user ON user_point_log (user_id, id);

ALTER TABLE app_user ADD COLUMN points INTEGER NOT NULL DEFAULT 0;
ALTER TABLE app_user ADD COLUMN level INTEGER NOT NULL DEFAULT 1;
ALTER TABLE app_user ADD CONSTRAINT chk_user_points CHECK (points >= 0);
ALTER TABLE app_user ADD CONSTRAINT chk_user_level CHECK (level BETWEEN 1 AND 10);

CREATE TABLE user_badge (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    badge_code VARCHAR(32) NOT NULL,
    earned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, badge_code),
    CONSTRAINT fk_user_badge_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

-- ============ 4. 问答社区 ============
CREATE TABLE question (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    content TEXT NOT NULL,
    category VARCHAR(32) NOT NULL DEFAULT 'GENERAL',
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    view_count INTEGER NOT NULL DEFAULT 0,
    answer_count INTEGER NOT NULL DEFAULT 0,
    like_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_question_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT chk_question_title CHECK (char_length(btrim(title)) BETWEEN 1 AND 200),
    CONSTRAINT chk_question_status CHECK (status IN ('OPEN', 'RESOLVED', 'CLOSED')),
    CONSTRAINT chk_question_views CHECK (view_count >= 0),
    CONSTRAINT chk_question_answers CHECK (answer_count >= 0)
);
CREATE TRIGGER cy_question_updated_at
    BEFORE UPDATE ON question
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();
CREATE INDEX idx_question_status ON question (status, id);
CREATE INDEX idx_question_category ON question (category, id);
CREATE INDEX idx_question_user ON question (user_id, id);

CREATE TABLE answer (
    id BIGSERIAL PRIMARY KEY,
    question_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    is_accepted SMALLINT NOT NULL DEFAULT 0,
    like_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_answer_question FOREIGN KEY (question_id) REFERENCES question (id) ON DELETE CASCADE,
    CONSTRAINT fk_answer_user FOREIGN KEY (user_id) REFERENCES app_user (id)
);
CREATE TRIGGER cy_answer_updated_at
    BEFORE UPDATE ON answer
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();
CREATE INDEX idx_answer_question ON answer (question_id, id);
CREATE INDEX idx_answer_user ON answer (user_id, id);

-- ============ 5. 作品打赏 ============
CREATE TABLE reward_record (
    id BIGSERIAL PRIMARY KEY,
    sender_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,
    work_id BIGINT,
    amount INTEGER NOT NULL,
    message VARCHAR(200),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reward_sender FOREIGN KEY (sender_id) REFERENCES app_user (id),
    CONSTRAINT fk_reward_receiver FOREIGN KEY (receiver_id) REFERENCES app_user (id),
    CONSTRAINT fk_reward_work FOREIGN KEY (work_id) REFERENCES work (id) ON DELETE SET NULL,
    CONSTRAINT chk_reward_amount CHECK (amount > 0),
    CONSTRAINT chk_reward_message CHECK (message IS NULL OR char_length(message) <= 200)
);
CREATE INDEX idx_reward_receiver ON reward_record (receiver_id, id);
CREATE INDEX idx_reward_sender ON reward_record (sender_id, id);
CREATE INDEX idx_reward_work ON reward_record (work_id, id);

-- ============ 6. 非遗文化日历 ============
CREATE TABLE heritage_event (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    event_date DATE NOT NULL,
    description VARCHAR(2000),
    category VARCHAR(32) NOT NULL DEFAULT 'FESTIVAL',
    cover_url VARCHAR(500),
    location VARCHAR(200),
    status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_heritage_title CHECK (char_length(btrim(title)) BETWEEN 1 AND 100),
    CONSTRAINT chk_heritage_category CHECK (category IN ('FESTIVAL', 'CEREMONY', 'EXHIBITION', 'WORKSHOP')),
    CONSTRAINT chk_heritage_status CHECK (status IN ('DRAFT', 'PUBLISHED'))
);
CREATE TRIGGER cy_heritage_event_updated_at
    BEFORE UPDATE ON heritage_event
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();
CREATE INDEX idx_heritage_date ON heritage_event (event_date, id);
CREATE INDEX idx_heritage_status ON heritage_event (status, event_date);
