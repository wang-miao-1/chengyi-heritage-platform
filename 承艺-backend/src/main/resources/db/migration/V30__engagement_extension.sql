-- V30：扩展功能——每日签到、非遗答题闯关、每日非遗知识

-- ============ 1. 每日签到 ============
CREATE TABLE check_in_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    check_date DATE NOT NULL,
    streak_days INT NOT NULL DEFAULT 1,
    points_awarded INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_checkin_user_date (user_id, check_date),
    CONSTRAINT fk_checkin_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_checkin_user ON check_in_record (user_id, check_date);

-- ============ 2. 非遗答题闯关 ============
CREATE TABLE heritage_quiz_question (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    category VARCHAR(32) NOT NULL DEFAULT 'GENERAL',
    question VARCHAR(500) NOT NULL,
    option_a VARCHAR(200) NOT NULL,
    option_b VARCHAR(200) NOT NULL,
    option_c VARCHAR(200) NOT NULL,
    option_d VARCHAR(200) NOT NULL,
    correct_option CHAR(1) NOT NULL COMMENT 'A/B/C/D',
    explanation VARCHAR(1000) NULL,
    difficulty VARCHAR(16) NOT NULL DEFAULT 'EASY' COMMENT 'EASY / MEDIUM / HARD',
    status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT 'DRAFT / PUBLISHED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_hquiz_correct CHECK (correct_option IN ('A', 'B', 'C', 'D')),
    CONSTRAINT chk_hquiz_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT chk_hquiz_status CHECK (status IN ('DRAFT', 'PUBLISHED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_hquiz_category ON heritage_quiz_question (category, id);
CREATE INDEX idx_hquiz_status ON heritage_quiz_question (status, difficulty);

CREATE TABLE heritage_quiz_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    question_id BIGINT NOT NULL,
    selected_option CHAR(1) NOT NULL,
    is_correct TINYINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_hquiz_record_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_hquiz_record_question FOREIGN KEY (question_id) REFERENCES heritage_quiz_question (id) ON DELETE CASCADE,
    CONSTRAINT chk_hquiz_selected CHECK (selected_option IN ('A', 'B', 'C', 'D'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_hquiz_record_user ON heritage_quiz_record (user_id, id);
CREATE INDEX idx_hquiz_record_question ON heritage_quiz_record (question_id, is_correct);

-- ============ 3. 每日非遗知识 ============
CREATE TABLE daily_knowledge (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(120) NOT NULL,
    content VARCHAR(2000) NOT NULL,
    category VARCHAR(32) NOT NULL DEFAULT 'GENERAL',
    publish_date DATE NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED' COMMENT 'DRAFT / PUBLISHED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_daily_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT chk_daily_title CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 120)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_daily_date ON daily_knowledge (status, publish_date);

-- ============ 4. 题库种子数据 ============
INSERT INTO heritage_quiz_question (category, question, option_a, option_b, option_c, option_d, correct_option, explanation, difficulty, status) VALUES
('CRAFT', '中国四大名绣不包括下列哪一项？', '苏绣', '湘绣', '鲁绣', '蜀绣', 'C', '中国四大名绣为苏绣、湘绣、粤绣、蜀绣，鲁绣属于地方绣种。', 'EASY', 'PUBLISHED'),
('CRAFT', '景德镇以烧制哪种瓷器闻名于世？', '青花瓷', '唐三彩', '汝窑', '建盏', 'A', '景德镇自元代起成为青花瓷的重要产地，被誉为"瓷都"。', 'EASY', 'PUBLISHED'),
('CRAFT', '剪纸艺术中最常见的载体材料是？', '宣纸', '红纸', '绸缎', '竹片', 'B', '传统剪纸多用红纸剪刻而成，寓意吉祥。', 'EASY', 'PUBLISHED'),
('CRAFT', '被誉为"百戏之祖"的传统戏曲是？', '京剧', '昆曲', '越剧', '黄梅戏', 'B', '昆曲被称为"百戏之祖"，2001 年入选联合国"人类口头和非物质遗产代表作"。', 'MEDIUM', 'PUBLISHED'),
('CRAFT', '皮影戏中用于操纵影人的主要道具是？', '竹签', '铁钩', '木杆', '丝线', 'A', '皮影艺人通过竹签操纵影人完成各种动作。', 'MEDIUM', 'PUBLISHED'),
('CRAFT', '中国四大名砚中产于广东的是？', '歙砚', '端砚', '洮砚', '澄泥砚', 'B', '端砚产于广东肇庆，为中国四大名砚之首。', 'MEDIUM', 'PUBLISHED'),
('HISTORY', '中国非物质文化遗产保护法正式施行于哪一年？', '2006 年', '2011 年', '2014 年', '2018 年', 'B', '《中华人民共和国非物质文化遗产法》自 2011 年 6 月 1 日起施行。', 'MEDIUM', 'PUBLISHED'),
('HISTORY', '昆曲入选联合国非遗名录是在哪一年？', '1998 年', '2001 年', '2006 年', '2010 年', 'B', '2001 年昆曲被列入首批"人类口头和非物质遗产代表作"。', 'HARD', 'PUBLISHED'),
('CRAFT', '景泰蓝工艺的正式名称是？', '铜胎掐丝珐琅', '鎏金', '錾刻', '花丝镶嵌', 'A', '景泰蓝学名铜胎掐丝珐琅，因明代景泰年间盛行且多用蓝色而得名。', 'HARD', 'PUBLISHED'),
('CRAFT', '宣纸的故乡位于哪个省份？', '浙江', '安徽', '江苏', '江西', 'B', '宣纸产于安徽泾县，因唐代在宣州集散而得名。', 'EASY', 'PUBLISHED'),
('CRAFT', '中国传统木结构建筑中不用钉子的连接方式叫？', '榫卯', '铆接', '焊接', '绑扎', 'A', '榫卯是传统木构建筑的核心连接工艺，不用一钉一铆。', 'EASY', 'PUBLISHED'),
('CRAFT', '二十四节气中表示夏季开始的是？', '立夏', '小满', '芒种', '夏至', 'A', '立夏是夏季的第一个节气，标志着夏季的开始。', 'EASY', 'PUBLISHED'),
('CRAFT', '风筝古称"纸鸢"，其主要骨架材料是？', '竹篾', '木条', '铁丝', '塑料', 'A', '传统风筝以竹篾扎制骨架，糊以纸或绢。', 'EASY', 'PUBLISHED'),
('CRAFT', '中国最早的文字之一、刻于龟甲兽骨上的是？', '甲骨文', '金文', '小篆', '隶书', 'A', '甲骨文是商代刻在龟甲和兽骨上的文字，是最早的成熟汉字体系之一。', 'MEDIUM', 'PUBLISHED'),
('CRAFT', '面塑俗称"捏面人"，其主要原料是？', '糯米粉和面粉', '石膏', '陶土', '树脂', 'A', '面塑以糯米粉、面粉为主料，加入颜料捏制而成。', 'EASY', 'PUBLISHED');

-- ============ 5. 每日知识种子数据 ============
INSERT INTO daily_knowledge (title, content, category, publish_date, status) VALUES
('青花瓷为何"白地蓝花"', '青花瓷以钴料在素胎上绘画，再罩透明釉高温一次烧成，钴料发色呈现浓艳的蓝色，与洁白胎体形成鲜明对比，故有"白地蓝花"之称。', 'CRAFT', '2026-12-12', 'PUBLISHED'),
('榫卯：不用钉子的智慧', '榫卯结构通过构件上的凸榫与凹卯相互咬合，实现稳固连接。它不仅能承受较大荷载，还允许木材随湿度变化微调，是中国传统木作的核心技艺。', 'CRAFT', '2026-12-13', 'PUBLISHED'),
('二十四节气与农耕', '二十四节气是古人根据太阳周年运动总结出的时间知识体系，指导农事活动与日常生活，2016 年被列入联合国教科文组织人类非物质文化遗产代表作名录。', 'HISTORY', '2026-12-14', 'PUBLISHED'),
('剪纸的吉祥寓意', '传统剪纸常以谐音、象征手法表达祝福，如蝙蝠寓意"福"、莲花与鱼寓意"连年有余"、牡丹象征富贵，是民间审美与生活智慧的结合。', 'CRAFT', '2026-12-15', 'PUBLISHED');
