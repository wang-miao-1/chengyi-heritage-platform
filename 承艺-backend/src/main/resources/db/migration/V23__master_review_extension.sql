-- V23：传承人作品复核，同一传承人对同一作品仅保留一条复核记录
CREATE TABLE `master_work_review` (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    work_id BIGINT NOT NULL,
    master_user_id BIGINT NOT NULL,
    craftsmanship_score INT NOT NULL COMMENT '工艺规范，0-100',
    cultural_expression_score INT NOT NULL COMMENT '文化表达，0-100',
    creativity_score INT NOT NULL COMMENT '创意表现，0-100',
    completeness_score INT NOT NULL COMMENT '完成度，0-100',
    total_score INT NOT NULL COMMENT '四维平均分，四舍五入取整',
    review_comment VARCHAR(2000) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_master_work_review UNIQUE (work_id, master_user_id),
    CONSTRAINT chk_master_review_craftsmanship CHECK (craftsmanship_score BETWEEN 0 AND 100),
    CONSTRAINT chk_master_review_culture CHECK (cultural_expression_score BETWEEN 0 AND 100),
    CONSTRAINT chk_master_review_creativity CHECK (creativity_score BETWEEN 0 AND 100),
    CONSTRAINT chk_master_review_completeness CHECK (completeness_score BETWEEN 0 AND 100),
    CONSTRAINT chk_master_review_total CHECK (total_score BETWEEN 0 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='传承人作品复核';

CREATE INDEX idx_master_review_master ON `master_work_review` (`master_user_id`, `updated_at`);
CREATE INDEX idx_master_review_work ON `master_work_review` (`work_id`, `updated_at`);
