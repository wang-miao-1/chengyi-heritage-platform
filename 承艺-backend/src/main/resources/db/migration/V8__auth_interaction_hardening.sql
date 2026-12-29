-- V8：认证与互动安全加固
-- 所有 DDL 均通过 information_schema 判断，兼容不支持 ADD COLUMN/INDEX IF NOT EXISTS 的 MySQL。

-- 令牌版本：改密、注销、禁用及角色变更时递增，旧 JWT 随即失效。
SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'token_version') = 0,
    'ALTER TABLE `user` ADD COLUMN `token_version` BIGINT NOT NULL DEFAULT 0 COMMENT ''令牌版本，账号安全信息变更时递增'' AFTER `status`',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 历史异常数据只保留每个用户每个目标最早的一条互动记录，保证补唯一索引安全。
DELETE l1 FROM like_record l1
INNER JOIN like_record l2
    ON l2.user_id = l1.user_id
   AND l2.target_type = l1.target_type
   AND l2.target_id = l1.target_id
   AND l2.id < l1.id;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'like_record'
       AND index_name = 'uk_user_target' AND non_unique = 0) = 0,
    'ALTER TABLE like_record ADD UNIQUE KEY uk_user_target (user_id, target_type, target_id)',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

DELETE f1 FROM favorite_record f1
INNER JOIN favorite_record f2
    ON f2.user_id = f1.user_id
   AND f2.target_type = f1.target_type
   AND f2.target_id = f1.target_id
   AND f2.id < f1.id;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'favorite_record'
       AND index_name = 'uk_user_target' AND non_unique = 0) = 0,
    'ALTER TABLE favorite_record ADD UNIQUE KEY uk_user_target (user_id, target_type, target_id)',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 收藏总数及按目标过滤使用，避免随收藏量增长退化为全表扫描。
SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'favorite_record'
       AND index_name = 'idx_favorite_target') = 0,
    'ALTER TABLE favorite_record ADD KEY idx_favorite_target (target_type, target_id)',
    'SELECT 1'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
