-- 令牌版本、历史互动去重及收藏目标索引。

ALTER TABLE "user" ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;

DELETE FROM like_record l1
USING like_record l2
WHERE l2.user_id = l1.user_id
  AND l2.target_type = l1.target_type
  AND l2.target_id = l1.target_id
  AND l2.id < l1.id;

DELETE FROM favorite_record f1
USING favorite_record f2
WHERE f2.user_id = f1.user_id
  AND f2.target_type = f1.target_type
  AND f2.target_id = f1.target_id
  AND f2.id < f1.id;

CREATE INDEX idx_favorite_target ON favorite_record (target_type, target_id);
