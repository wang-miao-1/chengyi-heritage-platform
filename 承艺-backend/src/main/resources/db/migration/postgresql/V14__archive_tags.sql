-- 独立档案标签；档案历史 CSV 数据保持不变。
CREATE TABLE archive_tag (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(30) NOT NULL,
    enabled SMALLINT NOT NULL DEFAULT 1,
    sort INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_archive_tag_name UNIQUE (name),
    CONSTRAINT chk_archive_tag_name_length CHECK (char_length(btrim(name)) BETWEEN 1 AND 30)
);
CREATE INDEX idx_archive_tag_public ON archive_tag (enabled, sort, id);
CREATE TRIGGER cy_archive_tag_updated_at
    BEFORE UPDATE ON archive_tag
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

INSERT INTO archive_tag (name, enabled, sort) VALUES
    ('剪纸', 1, 10),
    ('刺绣', 1, 20),
    ('木雕', 1, 30),
    ('竹编', 1, 40),
    ('瓷器', 1, 50),
    ('皮影', 1, 60)
ON CONFLICT (name) DO NOTHING;
