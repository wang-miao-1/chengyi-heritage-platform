-- V1__init.sql —— 承艺后端初始表结构（Flyway 版本迁移脚本 V1）
-- 作用：应用首次启动时由 Flyway 自动执行，创建阶段一所需的基础表
-- 说明：覆盖用户、非遗档案、作品、AI 任务记录四张核心表

-- 用户表：记录登录账号、角色与个人资料
CREATE TABLE `user` (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '用户主键',
    phone      VARCHAR(20)  NOT NULL UNIQUE COMMENT '手机号，登录凭证',
    password   VARCHAR(100) NOT NULL COMMENT '密码（密文存储，后续 BCrypt 加密）',
    nickname   VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
    role       VARCHAR(20)  NOT NULL DEFAULT 'LEARNER' COMMENT '角色：LEARNER/MASTER/ADMIN',
    avatar_url VARCHAR(255) DEFAULT NULL COMMENT '头像地址',
    created_at DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 非遗档案表：剪纸、刺绣两门技艺的图文档案
CREATE TABLE `archive` (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '档案主键',
    name        VARCHAR(100) NOT NULL COMMENT '档案名称',
    craft_type  VARCHAR(20)  NOT NULL COMMENT '技艺分类：剪纸/刺绣',
    intro       TEXT         DEFAULT NULL COMMENT '简介',
    steps       TEXT         DEFAULT NULL COMMENT '工序步骤（JSON 或分步文本）',
    cover_url   VARCHAR(255) DEFAULT NULL COMMENT '封面图地址',
    created_by  BIGINT       DEFAULT NULL COMMENT '创建人（传承人 id）',
    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='非遗档案表';

-- 作品表：学员上传的练习作品，记录 AI 评分与建议
CREATE TABLE `work` (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '作品主键',
    user_id     BIGINT       NOT NULL COMMENT '上传用户 id',
    archive_id  BIGINT       DEFAULT NULL COMMENT '关联档案 id',
    title       VARCHAR(100) DEFAULT NULL COMMENT '作品标题',
    image_url   VARCHAR(255) NOT NULL COMMENT '作品图片地址',
    ai_score    INT          DEFAULT NULL COMMENT 'AI 点评评分（0-100）',
    ai_advice   TEXT         DEFAULT NULL COMMENT 'AI 点评建议',
    status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/APPROVED/REJECTED',
    created_at  DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='作品表';

-- AI 任务记录表：记录每次 AI 调用（点评/拆招/识艺/生纹）用于日志与配额
CREATE TABLE `ai_task` (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '任务主键',
    user_id      BIGINT       NOT NULL COMMENT '调用用户 id',
    task_type    VARCHAR(20)  NOT NULL COMMENT '任务类型：REVIEW/BREAKDOWN/RECOGNIZE/GENERATE',
    input_url    VARCHAR(255) DEFAULT NULL COMMENT '输入资源地址（图片/视频）',
    output_text  TEXT         DEFAULT NULL COMMENT 'AI 输出文本',
    status       VARCHAR(20)  NOT NULL DEFAULT 'RUNNING' COMMENT '状态：RUNNING/SUCCESS/FAILED',
    created_at   DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 任务记录表';
