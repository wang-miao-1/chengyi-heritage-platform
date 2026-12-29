-- V23：传承人作品复核，同一传承人对同一作品仅保留一条复核记录
CREATE TABLE master_work_review (
    id BIGSERIAL PRIMARY KEY,
    work_id BIGINT NOT NULL,
    master_user_id BIGINT NOT NULL,
    craftsmanship_score INTEGER NOT NULL,
    cultural_expression_score INTEGER NOT NULL,
    creativity_score INTEGER NOT NULL,
    completeness_score INTEGER NOT NULL,
    total_score INTEGER NOT NULL,
    review_comment VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_master_work_review UNIQUE (work_id, master_user_id),
    CONSTRAINT chk_master_review_craftsmanship CHECK (craftsmanship_score BETWEEN 0 AND 100),
    CONSTRAINT chk_master_review_culture CHECK (cultural_expression_score BETWEEN 0 AND 100),
    CONSTRAINT chk_master_review_creativity CHECK (creativity_score BETWEEN 0 AND 100),
    CONSTRAINT chk_master_review_completeness CHECK (completeness_score BETWEEN 0 AND 100),
    CONSTRAINT chk_master_review_total CHECK (total_score BETWEEN 0 AND 100)
);

CREATE INDEX idx_master_review_master ON master_work_review (master_user_id, updated_at);
CREATE INDEX idx_master_review_work ON master_work_review (work_id, updated_at);
CREATE TRIGGER cy_master_work_review_updated_at
    BEFORE UPDATE ON master_work_review
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();
