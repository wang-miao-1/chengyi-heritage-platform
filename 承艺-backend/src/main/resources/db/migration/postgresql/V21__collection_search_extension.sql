-- V21：自定义收藏夹、登录搜索历史与匿名聚合热门搜索事件
CREATE TABLE favorite_folder (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_favorite_folder_user_name UNIQUE (user_id, name),
    CONSTRAINT chk_favorite_folder_name_length CHECK (char_length(btrim(name)) BETWEEN 1 AND 30)
);
CREATE INDEX idx_favorite_folder_user ON favorite_folder (user_id, id);

ALTER TABLE favorite_record ADD COLUMN folder_id BIGINT;
ALTER TABLE favorite_record ADD CONSTRAINT fk_favorite_record_folder
    FOREIGN KEY (folder_id) REFERENCES favorite_folder (id) ON DELETE SET NULL;
CREATE INDEX idx_favorite_user_folder ON favorite_record (user_id, folder_id, id);

CREATE TABLE search_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    keyword VARCHAR(100) NOT NULL,
    last_searched_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_search_history_user_keyword UNIQUE (user_id, keyword),
    CONSTRAINT chk_search_history_keyword_length CHECK (char_length(btrim(keyword)) BETWEEN 1 AND 100)
);
CREATE INDEX idx_search_history_user_recent ON search_history (user_id, last_searched_at DESC, id DESC);

CREATE TABLE search_event (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    keyword VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_search_event_keyword_length CHECK (char_length(btrim(keyword)) BETWEEN 1 AND 100)
);
CREATE INDEX idx_search_event_keyword ON search_event (keyword, id);
