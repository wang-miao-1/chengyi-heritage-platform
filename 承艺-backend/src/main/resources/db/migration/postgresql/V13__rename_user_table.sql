-- user 是 PostgreSQL 保留字；重命名后应用无需按数据库方言拼接标识符。
ALTER TABLE "user" RENAME TO app_user;
