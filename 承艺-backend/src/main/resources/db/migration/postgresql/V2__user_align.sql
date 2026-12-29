-- 用户账号状态、更新时间与 RBAC 索引。

ALTER TABLE "user"
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;

CREATE TRIGGER cy_user_updated_at
    BEFORE UPDATE ON "user"
    FOR EACH ROW EXECUTE FUNCTION cy_set_updated_at();

CREATE INDEX idx_user_role ON "user" (role);
CREATE INDEX idx_user_status ON "user" (status);
