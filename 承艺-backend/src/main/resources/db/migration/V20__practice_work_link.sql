-- V20：打通「课程章节练习 → 作品 → 展厅」，并保留旧练习记录关联
ALTER TABLE `work`
    ADD COLUMN `course_id` BIGINT NULL AFTER `archive_id`,
    ADD COLUMN `chapter_id` BIGINT NULL AFTER `course_id`;

CREATE INDEX `idx_work_course_chapter` ON `work` (`course_id`, `chapter_id`);

ALTER TABLE `practice_submission`
    ADD COLUMN `work_id` BIGINT NULL AFTER `chapter_id`;

CREATE INDEX `idx_practice_work` ON `practice_submission` (`work_id`);
