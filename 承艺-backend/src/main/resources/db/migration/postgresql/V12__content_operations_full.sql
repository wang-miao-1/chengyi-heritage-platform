-- 内容全生命周期、运营位、公开配置与真实访问统计。

ALTER TABLE craft_category
    ADD COLUMN enabled SMALLINT NOT NULL DEFAULT 1,
    ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
CREATE TRIGGER cy_craft_category_updated_at
    BEFORE UPDATE ON craft_category
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

ALTER TABLE archive
    ADD COLUMN rich_content TEXT,
    ADD COLUMN gallery_urls TEXT,
    ADD COLUMN video_clips TEXT,
    ADD COLUMN master_id BIGINT,
    ADD COLUMN review_remark VARCHAR(500),
    ADD COLUMN reviewed_by BIGINT,
    ADD COLUMN reviewed_at TIMESTAMP,
    ADD COLUMN view_count BIGINT NOT NULL DEFAULT 0;

ALTER TABLE archive_step
    ADD COLUMN start_seconds INTEGER,
    ADD COLUMN end_seconds INTEGER,
    ADD COLUMN media_url VARCHAR(512);

ALTER TABLE work
    ADD COLUMN description TEXT,
    ADD COLUMN craft_story TEXT,
    ADD COLUMN reviewed_at TIMESTAMP;

ALTER TABLE post
    ADD COLUMN review_remark VARCHAR(500),
    ADD COLUMN reviewed_by BIGINT,
    ADD COLUMN reviewed_at TIMESTAMP,
    ADD COLUMN view_count BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
CREATE TRIGGER cy_post_updated_at
    BEFORE UPDATE ON post
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

UPDATE work SET tag = 'MASTER_ORIGINAL' WHERE tag = 'ORIGINAL';
UPDATE work SET tag = 'AI_INNOVATION' WHERE tag = 'AI';
UPDATE work SET tag = 'LEARNER_PRACTICE' WHERE tag = 'LEARNER' OR tag IS NULL OR tag = '';

ALTER TABLE archive
    ALTER COLUMN craft_type TYPE VARCHAR(50),
    ALTER COLUMN tags TYPE VARCHAR(1024);
ALTER TABLE work ALTER COLUMN audit_remark TYPE VARCHAR(500);
ALTER TABLE post
    ALTER COLUMN image_urls TYPE TEXT,
    ALTER COLUMN status SET DEFAULT 'PENDING';

CREATE TABLE operation_placement (
    id BIGSERIAL PRIMARY KEY,
    position VARCHAR(40) NOT NULL,
    title VARCHAR(100) NOT NULL,
    subtitle VARCHAR(255),
    image_url VARCHAR(512),
    target_type VARCHAR(20) NOT NULL DEFAULT 'NONE',
    target_id BIGINT,
    link_url VARCHAR(512),
    sort INTEGER NOT NULL DEFAULT 0,
    enabled SMALLINT NOT NULL DEFAULT 1,
    start_at TIMESTAMP,
    end_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_placement_public ON operation_placement (position, enabled, sort);
CREATE INDEX idx_placement_target ON operation_placement (target_type, target_id);
CREATE TRIGGER cy_operation_placement_updated_at
    BEFORE UPDATE ON operation_placement
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE TABLE operation_config (
    id BIGSERIAL PRIMARY KEY,
    config_key VARCHAR(80) NOT NULL,
    config_value TEXT,
    description VARCHAR(255),
    is_public SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_operation_config_key UNIQUE (config_key)
);
CREATE TRIGGER cy_operation_config_updated_at
    BEFORE UPDATE ON operation_config
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE TABLE site_visit (
    id BIGSERIAL PRIMARY KEY,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT,
    page_path VARCHAR(255),
    user_id BIGINT,
    visitor_hash CHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_visit_created ON site_visit (created_at);
CREATE INDEX idx_visit_target ON site_visit (target_type, target_id, created_at);
CREATE INDEX idx_visit_visitor ON site_visit (visitor_hash, created_at);
