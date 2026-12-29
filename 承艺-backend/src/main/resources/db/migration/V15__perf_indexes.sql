-- V15__perf_indexes.sql —— 高频查询索引补齐（MySQL）
-- 说明：V4 已建 idx_work_status，V7 已建 comment(target_type, target_id) 与 booking(user_id) 前缀索引，
--       V10 已建 idx_ai_replay / idx_ai_type_created，故此处只补两条真正缺失的索引。

-- 档案作品列表与作品画廊按 archive_id 过滤，目前无对应索引
CREATE INDEX idx_work_archive ON `work` (`archive_id`);

-- 管理端 AI 任务列表按 status 过滤：现有索引均不以 status 开头
CREATE INDEX idx_ai_status_created ON `ai_task` (`status`, `created_at`);
