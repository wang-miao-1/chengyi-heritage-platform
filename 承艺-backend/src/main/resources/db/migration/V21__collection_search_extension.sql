-- V21：自定义收藏夹、登录搜索历史与匿名聚合热门搜索事件
CREATE TABLE favorite_folder (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(30) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_favorite_folder_user_name (user_id, name),
    KEY idx_favorite_folder_user (user_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE favorite_record
    ADD COLUMN folder_id BIGINT NULL AFTER target_id,
    ADD KEY idx_favorite_user_folder (user_id, folder_id, id),
    ADD CONSTRAINT fk_favorite_record_folder FOREIGN KEY (folder_id)
        REFERENCES favorite_folder (id) ON DELETE SET NULL;

CREATE TABLE search_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    keyword VARCHAR(100) NOT NULL,
    last_searched_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_search_history_user_keyword (user_id, keyword),
    KEY idx_search_history_user_recent (user_id, last_searched_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE search_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    keyword VARCHAR(100) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_search_event_keyword (keyword, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
