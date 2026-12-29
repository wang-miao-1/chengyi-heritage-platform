-- 独立档案标签；档案历史 CSV 数据保持不变。
CREATE TABLE IF NOT EXISTS `archive_tag` (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(30) NOT NULL,
    enabled TINYINT NOT NULL DEFAULT 1,
    sort INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_archive_tag_name (name),
    CONSTRAINT chk_archive_tag_name_length CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 1 AND 30),
    KEY idx_archive_tag_public (enabled, sort, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='档案标签';

INSERT IGNORE INTO `archive_tag` (name, enabled, sort) VALUES
    ('剪纸', 1, 10),
    ('刺绣', 1, 20),
    ('木雕', 1, 30),
    ('竹编', 1, 40),
    ('瓷器', 1, 50),
    ('皮影', 1, 60);
