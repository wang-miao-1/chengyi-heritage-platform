-- 课程测验、作答明细与错题本
CREATE TABLE course_quiz (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    pass_score INT NOT NULL DEFAULT 60,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_course_quiz_course (course_id),
    CONSTRAINT chk_course_quiz_pass_score CHECK (pass_score BETWEEN 0 AND 100),
    CONSTRAINT chk_course_quiz_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT fk_course_quiz_course FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE quiz_question (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    quiz_id BIGINT NOT NULL,
    question_type VARCHAR(16) NOT NULL,
    stem VARCHAR(1000) NOT NULL,
    options_json TEXT NOT NULL,
    correct_options_json TEXT NOT NULL,
    explanation VARCHAR(2000) NULL,
    seq INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_quiz_question_seq (quiz_id, seq),
    CONSTRAINT chk_quiz_question_type CHECK (question_type IN ('SINGLE', 'MULTIPLE', 'TRUE_FALSE')),
    CONSTRAINT chk_quiz_question_seq CHECK (seq > 0),
    CONSTRAINT fk_quiz_question_quiz FOREIGN KEY (quiz_id) REFERENCES course_quiz (id) ON DELETE CASCADE,
    INDEX idx_quiz_question_quiz (quiz_id, seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE quiz_attempt (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    quiz_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    score DECIMAL(5, 2) NOT NULL,
    correct_count INT NOT NULL,
    question_count INT NOT NULL,
    passed BOOLEAN NOT NULL,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_quiz_attempt_score CHECK (score BETWEEN 0 AND 100),
    CONSTRAINT chk_quiz_attempt_correct CHECK (correct_count >= 0 AND correct_count <= question_count),
    CONSTRAINT chk_quiz_attempt_questions CHECK (question_count > 0),
    CONSTRAINT fk_quiz_attempt_quiz FOREIGN KEY (quiz_id) REFERENCES course_quiz (id) ON DELETE CASCADE,
    CONSTRAINT fk_quiz_attempt_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    INDEX idx_quiz_attempt_quiz_user (quiz_id, user_id, submitted_at),
    INDEX idx_quiz_attempt_user (user_id, submitted_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE quiz_attempt_answer (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attempt_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    selected_options_json TEXT NOT NULL,
    is_correct BOOLEAN NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_quiz_attempt_answer (attempt_id, question_id),
    CONSTRAINT fk_attempt_answer_attempt FOREIGN KEY (attempt_id) REFERENCES quiz_attempt (id) ON DELETE CASCADE,
    CONSTRAINT fk_attempt_answer_question FOREIGN KEY (question_id) REFERENCES quiz_question (id) ON DELETE CASCADE,
    INDEX idx_attempt_answer_question (question_id, is_correct)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE wrong_question (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    quiz_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    wrong_count INT NOT NULL DEFAULT 1,
    retry_count INT NOT NULL DEFAULT 0,
    last_wrong_at DATETIME NOT NULL,
    mastered_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_wrong_question_user_question (user_id, question_id),
    CONSTRAINT chk_wrong_question_status CHECK (status IN ('ACTIVE', 'MASTERED')),
    CONSTRAINT chk_wrong_question_wrong_count CHECK (wrong_count > 0),
    CONSTRAINT chk_wrong_question_retry_count CHECK (retry_count >= 0),
    CONSTRAINT chk_wrong_question_mastered CHECK (
        (status = 'ACTIVE' AND mastered_at IS NULL)
        OR (status = 'MASTERED' AND mastered_at IS NOT NULL)
    ),
    CONSTRAINT fk_wrong_question_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_wrong_question_course FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE CASCADE,
    CONSTRAINT fk_wrong_question_quiz FOREIGN KEY (quiz_id) REFERENCES course_quiz (id) ON DELETE CASCADE,
    CONSTRAINT fk_wrong_question_question FOREIGN KEY (question_id) REFERENCES quiz_question (id) ON DELETE CASCADE,
    INDEX idx_wrong_question_user_course (user_id, course_id, status, updated_at),
    INDEX idx_wrong_question_question (question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
