-- V12__content_operations_full.sql
-- 内容全生命周期、运营位、公开配置与真实访问统计。
-- 所有结构变更均可重复执行，不写入演示业务数据，不删除既有内容。

DROP PROCEDURE IF EXISTS cy_v12_add_column;
CREATE PROCEDURE cy_v12_add_column(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END;

CALL cy_v12_add_column('craft_category', 'enabled', 'TINYINT NOT NULL DEFAULT 1 COMMENT ''是否启用'' AFTER `sort`');
CALL cy_v12_add_column('craft_category', 'created_at', 'DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT ''创建时间''');
CALL cy_v12_add_column('craft_category', 'updated_at', 'DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT ''更新时间''');

CALL cy_v12_add_column('archive', 'rich_content', 'MEDIUMTEXT NULL COMMENT ''富文本正文'' AFTER `intro`');
CALL cy_v12_add_column('archive', 'gallery_urls', 'TEXT NULL COMMENT ''图集 URL JSON 数组'' AFTER `cover_video_url`');
CALL cy_v12_add_column('archive', 'video_clips', 'TEXT NULL COMMENT ''视频切片 JSON 数组'' AFTER `gallery_urls`');
CALL cy_v12_add_column('archive', 'master_id', 'BIGINT NULL COMMENT ''关联传承人用户 id'' AFTER `created_by`');
CALL cy_v12_add_column('archive', 'review_remark', 'VARCHAR(500) NULL COMMENT ''审核意见'' AFTER `status`');
CALL cy_v12_add_column('archive', 'reviewed_by', 'BIGINT NULL COMMENT ''审核人 id'' AFTER `review_remark`');
CALL cy_v12_add_column('archive', 'reviewed_at', 'DATETIME NULL COMMENT ''审核时间'' AFTER `reviewed_by`');
CALL cy_v12_add_column('archive', 'view_count', 'BIGINT NOT NULL DEFAULT 0 COMMENT ''真实详情访问量'' AFTER `reviewed_at`');

CALL cy_v12_add_column('archive_step', 'start_seconds', 'INT NULL COMMENT ''时间轴开始秒数'' AFTER `content`');
CALL cy_v12_add_column('archive_step', 'end_seconds', 'INT NULL COMMENT ''时间轴结束秒数'' AFTER `start_seconds`');
CALL cy_v12_add_column('archive_step', 'media_url', 'VARCHAR(512) NULL COMMENT ''步骤媒体地址'' AFTER `media_file_id`');

CALL cy_v12_add_column('work', 'description', 'TEXT NULL COMMENT ''作品说明'' AFTER `title`');
CALL cy_v12_add_column('work', 'craft_story', 'TEXT NULL COMMENT ''工艺故事'' AFTER `description`');
CALL cy_v12_add_column('work', 'reviewed_at', 'DATETIME NULL COMMENT ''审核时间'' AFTER `reviewed_by`');

CALL cy_v12_add_column('post', 'review_remark', 'VARCHAR(500) NULL COMMENT ''审核意见'' AFTER `status`');
CALL cy_v12_add_column('post', 'reviewed_by', 'BIGINT NULL COMMENT ''审核人 id'' AFTER `review_remark`');
CALL cy_v12_add_column('post', 'reviewed_at', 'DATETIME NULL COMMENT ''审核时间'' AFTER `reviewed_by`');
CALL cy_v12_add_column('post', 'view_count', 'BIGINT NOT NULL DEFAULT 0 COMMENT ''真实详情访问量'' AFTER `comment_count`');
CALL cy_v12_add_column('post', 'updated_at', 'DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT ''更新时间'' AFTER `created_at`');

DROP PROCEDURE cy_v12_add_column;

-- 历史标签统一为三类真实业务标签，既有公开内容状态不变。
UPDATE `work` SET `tag` = 'MASTER_ORIGINAL' WHERE `tag` = 'ORIGINAL';
UPDATE `work` SET `tag` = 'AI_INNOVATION' WHERE `tag` = 'AI';
UPDATE `work` SET `tag` = 'LEARNER_PRACTICE' WHERE `tag` = 'LEARNER' OR `tag` IS NULL OR `tag` = '';
ALTER TABLE `archive` MODIFY COLUMN `craft_type` VARCHAR(50) NOT NULL COMMENT '技艺分类';
ALTER TABLE `archive` MODIFY COLUMN `tags` VARCHAR(1024) NULL COMMENT '标签，逗号分隔';
ALTER TABLE `work` MODIFY COLUMN `audit_remark` VARCHAR(500) NULL COMMENT '审核意见';
ALTER TABLE `post` MODIFY COLUMN `image_urls` MEDIUMTEXT NULL COMMENT '图片 URL JSON 数组';
ALTER TABLE `post` MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PUBLISHED/REJECTED/HIDDEN';

CREATE TABLE IF NOT EXISTS `operation_placement` (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '运营位主键',
    position VARCHAR(40) NOT NULL COMMENT 'HOME_BANNER/HOME_RECOMMEND/GALLERY_RECOMMEND/COMMUNITY_RECOMMEND',
    title VARCHAR(100) NOT NULL COMMENT '标题',
    subtitle VARCHAR(255) NULL COMMENT '副标题',
    image_url VARCHAR(512) NULL COMMENT '图片地址',
    target_type VARCHAR(20) NOT NULL DEFAULT 'NONE' COMMENT 'ARCHIVE/WORK/POST/COURSE/EXTERNAL/NONE',
    target_id BIGINT NULL COMMENT '内容 id',
    link_url VARCHAR(512) NULL COMMENT '外部或站内链接',
    sort INT NOT NULL DEFAULT 0 COMMENT '排序值',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用',
    start_at DATETIME NULL COMMENT '生效时间',
    end_at DATETIME NULL COMMENT '失效时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_placement_public (position, enabled, sort),
    KEY idx_placement_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Banner 与推荐位';

CREATE TABLE IF NOT EXISTS `operation_config` (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '配置主键',
    config_key VARCHAR(80) NOT NULL COMMENT '配置键',
    config_value TEXT NULL COMMENT '配置值',
    description VARCHAR(255) NULL COMMENT '配置说明',
    is_public TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许公开读取',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_operation_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运营配置';

CREATE TABLE IF NOT EXISTS `site_visit` (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '访问记录主键',
    target_type VARCHAR(20) NOT NULL COMMENT 'PAGE/ARCHIVE/WORK/POST',
    target_id BIGINT NULL COMMENT '内容 id，页面访问为空',
    page_path VARCHAR(255) NULL COMMENT '站内页面路径',
    user_id BIGINT NULL COMMENT '登录用户 id',
    visitor_hash CHAR(64) NOT NULL COMMENT '访客摘要，不保存原始 IP',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '访问时间',
    KEY idx_visit_created (created_at),
    KEY idx_visit_target (target_type, target_id, created_at),
    KEY idx_visit_visitor (visitor_hash, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='真实访问事件持久化表';
