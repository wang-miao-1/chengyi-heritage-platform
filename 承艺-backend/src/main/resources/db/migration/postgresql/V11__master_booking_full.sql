-- 传承人练习点评与预约完整业务约束。

ALTER TABLE booking_slot
    ADD COLUMN updated_at TIMESTAMP,
    ADD CONSTRAINT chk_booking_slot_time CHECK (end_time > start_time),
    ADD CONSTRAINT chk_booking_slot_capacity CHECK (capacity BETWEEN 1 AND 100),
    ADD CONSTRAINT chk_booking_slot_booked CHECK (booked >= 0 AND booked <= capacity);
CREATE INDEX idx_master_date_time ON booking_slot (master_user_id, slot_date, start_time, end_time);
CREATE TRIGGER cy_booking_slot_updated_at
    BEFORE UPDATE ON booking_slot
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

ALTER TABLE booking
    ADD COLUMN confirmed_at TIMESTAMP,
    ADD COLUMN cancelled_at TIMESTAMP,
    ADD COLUMN completed_at TIMESTAMP,
    ADD COLUMN cancelled_by BIGINT,
    ADD CONSTRAINT uk_booking_user_slot UNIQUE (user_id, slot_id),
    ADD CONSTRAINT chk_booking_status CHECK (status IN ('PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED'));

CREATE TABLE master_practice (
    id BIGSERIAL PRIMARY KEY,
    work_id BIGINT NOT NULL,
    student_user_id BIGINT NOT NULL,
    course_id BIGINT,
    assigned_master_id BIGINT NOT NULL,
    score INTEGER,
    review_comment TEXT,
    reviewed_by BIGINT,
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT uk_master_practice_work UNIQUE (work_id),
    CONSTRAINT chk_practice_score CHECK (score IS NULL OR score BETWEEN 0 AND 100)
);
CREATE INDEX idx_practice_master ON master_practice (assigned_master_id, reviewed_at);
CREATE INDEX idx_practice_course ON master_practice (course_id);
CREATE INDEX idx_practice_student ON master_practice (student_user_id, created_at);
CREATE TRIGGER cy_master_practice_updated_at
    BEFORE UPDATE ON master_practice
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();
