-- 课程周学习目标：完成章节数与学习时长均从真实学习记录实时统计
CREATE TABLE learning_plan (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    week_start DATE NOT NULL,
    target_chapters INTEGER NOT NULL,
    target_minutes INTEGER NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    cancelled_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_learning_plan_user_course_week UNIQUE (user_id, course_id, week_start),
    CONSTRAINT chk_learning_plan_targets CHECK (target_chapters > 0 AND target_minutes BETWEEN 1 AND 10080),
    CONSTRAINT chk_learning_plan_week_monday CHECK (EXTRACT(ISODOW FROM week_start) = 1),
    CONSTRAINT chk_learning_plan_status CHECK (status IN ('ACTIVE', 'CANCELLED')),
    CONSTRAINT chk_learning_plan_cancelled_at CHECK (
        (status = 'ACTIVE' AND cancelled_at IS NULL)
        OR (status = 'CANCELLED' AND cancelled_at IS NOT NULL)
    )
);
CREATE INDEX idx_learning_plan_user_week ON learning_plan (user_id, week_start, id);
CREATE TRIGGER cy_learning_plan_updated_at
    BEFORE UPDATE ON learning_plan
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();
