-- AI 任务增加提示词与评分规则版本。

ALTER TABLE ai_task ADD COLUMN prompt_version INTEGER NOT NULL DEFAULT 1;
