-- V28：公开专题策展与策展作品条目
CREATE TABLE curated_collection (
    id BIGSERIAL PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    description VARCHAR(2000),
    cover_url VARCHAR(500),
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    published_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_curated_collection_owner FOREIGN KEY (owner_id) REFERENCES app_user (id),
    CONSTRAINT chk_curated_collection_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT chk_curated_collection_title CHECK (char_length(btrim(title)) BETWEEN 1 AND 100),
    CONSTRAINT chk_curated_collection_description CHECK (description IS NULL OR char_length(description) <= 2000),
    CONSTRAINT chk_curated_collection_cover CHECK (cover_url IS NULL OR char_length(cover_url) <= 500),
    CONSTRAINT chk_curated_collection_published CHECK (
        (status = 'DRAFT' AND published_at IS NULL)
        OR (status = 'PUBLISHED' AND published_at IS NOT NULL)
    )
);
CREATE INDEX idx_curated_collection_owner ON curated_collection (owner_id, id);
CREATE INDEX idx_curated_collection_public ON curated_collection (status, published_at, id);
CREATE TRIGGER cy_curated_collection_updated_at
    BEFORE UPDATE ON curated_collection
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE TABLE curated_collection_item (
    id BIGSERIAL PRIMARY KEY,
    collection_id BIGINT NOT NULL,
    work_id BIGINT NOT NULL,
    note VARCHAR(500),
    sort_order INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_curated_collection_item_work UNIQUE (collection_id, work_id),
    CONSTRAINT uk_curated_collection_item_sort UNIQUE (collection_id, sort_order),
    CONSTRAINT fk_curated_collection_item_collection FOREIGN KEY (collection_id)
        REFERENCES curated_collection (id) ON DELETE CASCADE,
    CONSTRAINT fk_curated_collection_item_work FOREIGN KEY (work_id) REFERENCES work (id),
    CONSTRAINT chk_curated_collection_item_note CHECK (note IS NULL OR char_length(note) <= 500),
    CONSTRAINT chk_curated_collection_item_sort CHECK (sort_order BETWEEN 0 AND 49)
);
CREATE INDEX idx_curated_collection_item_work ON curated_collection_item (work_id);
