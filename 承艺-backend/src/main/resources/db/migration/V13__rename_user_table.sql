-- user 在 PostgreSQL 中是保留字；统一使用非保留表名，保留全部用户数据和外键关系。
RENAME TABLE `user` TO `app_user`;
