-- 承艺后端初始表结构，与 MySQL V1 对应。

CREATE FUNCTION cy_set_updated_at() RETURNS TRIGGER AS $$
BEGIN
    IF NEW.updated_at IS NOT DISTINCT FROM OLD.updated_at THEN
        NEW.updated_at = CURRENT_TIMESTAMP;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TABLE "user" (
    id BIGSERIAL PRIMARY KEY,
    phone VARCHAR(20) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    nickname VARCHAR(50),
    role VARCHAR(20) NOT NULL DEFAULT 'LEARNER',
    avatar_url VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE archive (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    craft_type VARCHAR(20) NOT NULL,
    intro TEXT,
    steps TEXT,
    cover_url VARCHAR(255),
    created_by BIGINT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE work (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    archive_id BIGINT,
    title VARCHAR(100),
    image_url VARCHAR(255) NOT NULL,
    ai_score INTEGER,
    ai_advice TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE ai_task (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    task_type VARCHAR(20) NOT NULL,
    input_url VARCHAR(255),
    output_text TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'RUNNING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
