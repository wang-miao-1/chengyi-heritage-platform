-- V6：AI 任务增加提示词版本
-- 原因：评分规则升级（新增相关性闸门）后，旧任务的结果仍会被“同图回放”命中，
--      导致用户看到修改前的分数（例如苹果仍显示 82）。回放必须限定同一版本。
ALTER TABLE ai_task ADD COLUMN prompt_version INT NOT NULL DEFAULT 1 COMMENT '提示词/评分规则版本' AFTER retry_count;
