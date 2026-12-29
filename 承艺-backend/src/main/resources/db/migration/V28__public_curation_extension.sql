-- V28：公开专题策展与策展作品条目
CREATE TABLE curated_collection (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    description VARCHAR(2000) NULL,
    cover_url VARCHAR(500) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    published_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_curated_collection_owner FOREIGN KEY (owner_id) REFERENCES app_user (id),
    CONSTRAINT chk_curated_collection_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT chk_curated_collection_title CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 100),
    CONSTRAINT chk_curated_collection_description CHECK (description IS NULL OR CHAR_LENGTH(description) <= 2000),
    CONSTRAINT chk_curated_collection_cover CHECK (cover_url IS NULL OR CHAR_LENGTH(cover_url) <= 500),
    CONSTRAINT chk_curated_collection_published CHECK (
        (status = 'DRAFT' AND published_at IS NULL)
        OR (status = 'PUBLISHED' AND published_at IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_curated_collection_owner ON curated_collection (owner_id, id);
CREATE INDEX idx_curated_collection_public ON curated_collection (status, published_at, id);

CREATE TABLE curated_collection_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    collection_id BIGINT NOT NULL,
    work_id BIGINT NOT NULL,
    note VARCHAR(500) NULL,
    sort_order INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_curated_collection_item_work (collection_id, work_id),
    UNIQUE KEY uk_curated_collection_item_sort (collection_id, sort_order),
    CONSTRAINT fk_curated_collection_item_collection FOREIGN KEY (collection_id)
        REFERENCES curated_collection (id) ON DELETE CASCADE,
    CONSTRAINT fk_curated_collection_item_work FOREIGN KEY (work_id) REFERENCES work (id),
    CONSTRAINT chk_curated_collection_item_note CHECK (note IS NULL OR CHAR_LENGTH(note) <= 500),
    CONSTRAINT chk_curated_collection_item_sort CHECK (sort_order BETWEEN 0 AND 49)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_curated_collection_item_work ON curated_collection_item (work_id);
