-- V3__archive_module.sql —— 非遗档案模块
-- 作用：新增分类、工序步骤、标准作品三张表，补齐 archive 字段，并写入首批演示数据

-- 技艺分类：一级为技艺大类，二级可细分工序流派
CREATE TABLE `craft_category` (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '分类主键',
    parent_id  BIGINT      DEFAULT NULL COMMENT '父分类 id，一级为 NULL',
    name       VARCHAR(50) NOT NULL COMMENT '分类名称',
    level      INT         NOT NULL DEFAULT 1 COMMENT '层级：1 大类 / 2 子类',
    sort       INT         NOT NULL DEFAULT 0 COMMENT '排序值，越小越前'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技艺分类表';

-- 档案表补齐：分类、历史、地域、级别、状态与软删除
ALTER TABLE `archive`
    ADD COLUMN `category_id`    BIGINT       DEFAULT NULL COMMENT '所属分类 id' AFTER `id`,
    ADD COLUMN `history`        TEXT         DEFAULT NULL COMMENT '历史脉络' AFTER `intro`,
    ADD COLUMN `region`         VARCHAR(100) DEFAULT NULL COMMENT '发源地域' AFTER `history`,
    ADD COLUMN `heritage_level` VARCHAR(50)  DEFAULT NULL COMMENT '非遗级别：国家级/省级等' AFTER `region`,
    ADD COLUMN `status`         VARCHAR(16)  NOT NULL DEFAULT 'PUBLISHED' COMMENT '状态：DRAFT/PUBLISHED' AFTER `cover_url`,
    ADD COLUMN `updated_at`     DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间' AFTER `created_at`,
    ADD COLUMN `deleted`        TINYINT      NOT NULL DEFAULT 0 COMMENT '软删除标记：0 正常 / 1 已删' AFTER `updated_at`,
    MODIFY COLUMN `cover_url`   VARCHAR(512) DEFAULT NULL COMMENT '封面图地址';

-- 工序步骤拆表，保证顺序稳定，禁止再塞进单个 JSON 字符串
ALTER TABLE `archive` DROP COLUMN `steps`;

CREATE INDEX idx_archive_category ON `archive` (`category_id`);
CREATE INDEX idx_archive_status ON `archive` (`status`);
CREATE INDEX idx_archive_craft ON `archive` (`craft_type`);

CREATE TABLE `archive_step` (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '步骤主键',
    archive_id    BIGINT       NOT NULL COMMENT '所属档案 id',
    seq           INT          NOT NULL COMMENT '步骤序号，从 1 开始',
    title         VARCHAR(100) NOT NULL COMMENT '步骤标题',
    content       TEXT         DEFAULT NULL COMMENT '步骤说明',
    media_file_id BIGINT       DEFAULT NULL COMMENT '步骤配图文件 id',
    KEY idx_step_archive (archive_id, seq)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='档案工序步骤表';

-- 标准作品：用于 AI 点评的参照样本与传承人校准
CREATE TABLE `standard_work` (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '标准作品主键',
    archive_id         BIGINT       NOT NULL COMMENT '所属档案 id',
    title              VARCHAR(100) NOT NULL COMMENT '作品标题',
    image_file_id      BIGINT       DEFAULT NULL COMMENT '图片文件 id',
    annotation_json    TEXT         DEFAULT NULL COMMENT '标注信息 JSON',
    source             VARCHAR(100) DEFAULT NULL COMMENT '素材来源',
    authorization_note VARCHAR(255) DEFAULT NULL COMMENT '授权说明',
    KEY idx_standard_archive (archive_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='标准作品表';

-- ---------- 种子数据：分类 ----------
INSERT INTO `craft_category` (id, parent_id, name, level, sort) VALUES
    (1, NULL, '剪纸', 1, 10),
    (2, NULL, '刺绣', 1, 20);

-- ---------- 种子数据：档案 ----------
INSERT INTO `archive` (id, category_id, name, craft_type, intro, history, region, heritage_level, cover_url, status, created_by) VALUES
    (1, 1, '蔚县剪纸', '剪纸',
     '以阴刻为主、阳刻为辅，点染着色，色彩浓艳，构图饱满，是中国唯一以阴刻点彩见长的剪纸流派。',
     '蔚县剪纸起源于明代，最初为春节期间张贴的窗花，清代由单色发展为点染彩色，形成“绘、刻、染”三道核心工序，2006 年列入第一批国家级非物质文化遗产名录。',
     '河北张家口蔚县', '国家级',
     'https://trae-api-cn.mchost.guru/api/ide/v1/tool_text_to_image?prompt=traditional%20chinese%20paper%20cut%20art%20of%20a%20blooming%20peony%2C%20cinnabar%20red%20on%20rice%20paper%2C%20intricate%20negative%20space%2C%20flat%20scan%2C%20cultural%20heritage%20archive%20photo&image_size=landscape_4_3',
     'PUBLISHED', 2),
    (2, 1, '扬州剪纸', '剪纸',
     '线条清秀流畅，构图精巧雅致，尤擅花卉与蝶鸟题材，以“剪”为主，讲究一气呵成。',
     '扬州剪纸始于唐代，盛于明清，因盐商文化与文人审美而趋于精细，形成以张永寿为代表的“扬州花样”体系，2006 年列入国家级非物质文化遗产名录。',
     '江苏扬州', '国家级',
     'https://trae-api-cn.mchost.guru/api/ide/v1/tool_text_to_image?prompt=delicate%20yangzhou%20paper%20cut%20of%20a%20butterfly%20over%20plum%20blossom%2C%20fine%20lines%2C%20warm%20ivory%20paper%20background%2C%20flat%20lay%20photograph&image_size=landscape_4_3',
     'PUBLISHED', 2),
    (3, 1, '佛山剪纸', '剪纸',
     '以铜衬料、铜写料见长，刀法刚劲，色彩对比强烈，常与金银箔结合，富南国装饰趣味。',
     '佛山剪纸宋代已有记载，明清随佛山手工业与民俗祭祀兴盛，形成纯色、铜衬、铜写、铜凿等门类，2006 年列入第一批国家级非物质文化遗产名录。',
     '广东佛山', '国家级',
     'https://trae-api-cn.mchost.guru/api/ide/v1/tool_text_to_image?prompt=foshan%20paper%20cut%20tiger%20with%20copper%20foil%20accents%2C%20folk%20art%2C%20deep%20red%20and%20gold%2C%20museum%20archive%20scan&image_size=landscape_4_3',
     'PUBLISHED', 2),
    (4, 2, '苏绣', '刺绣',
     '以针代笔、以线代色，针法活泼，色彩雅致，双面绣为其代表，讲究“平、齐、细、密、匀、顺、和、光”。',
     '苏绣发源于苏州吴县一带，宋代已具规模，明清形成“精细雅洁”的地方风格，近代经沈寿等人改良针法并走向国际，2006 年列入国家级非物质文化遗产名录。',
     '江苏苏州', '国家级',
     'https://trae-api-cn.mchost.guru/api/ide/v1/tool_text_to_image?prompt=suzhou%20embroidery%20of%20a%20plum%20branch%20on%20silk%2C%20fine%20satin%20stitch%2C%20close%20up%2C%20soft%20natural%20light&image_size=landscape_4_3',
     'PUBLISHED', 2),
    (5, 2, '湘绣', '刺绣',
     '以狮虎题材著称，针法多变，鬅毛针使毛皮质感逼真，色彩层次丰富，风格豪放而写实。',
     '湘绣源于湖南民间刺绣，清末吸收苏绣与粤绣技法自成一派，鬅毛针的创制使其狮虎作品独树一帜，2006 年列入第一批国家级非物质文化遗产名录。',
     '湖南长沙', '国家级',
     'https://trae-api-cn.mchost.guru/api/ide/v1/tool_text_to_image?prompt=hunan%20embroidery%20of%20a%20tiger%20head%20on%20silk%2C%20dense%20stitching%2C%20rich%20colors%2C%20museum%20photograph&image_size=landscape_4_3',
     'PUBLISHED', 2),
    (6, 2, '蜀绣', '刺绣',
     '针法严谨，线片光亮，常用晕针表现色彩过渡，鲤鱼、熊猫、芙蓉鲤鱼为其经典题材。',
     '蜀绣又称川绣，与苏绣、湘绣、粤绣并称四大名绣，汉代已有记载，清代设劝工局专营，2006 年列入第一批国家级非物质文化遗产名录。',
     '四川成都', '国家级',
     'https://trae-api-cn.mchost.guru/api/ide/v1/tool_text_to_image?prompt=sichuan%20embroidery%20of%20carp%20and%20lotus%20on%20silk%2C%20bright%20threads%2C%20close%20up%20texture&image_size=landscape_4_3',
     'PUBLISHED', 2);

-- ---------- 种子数据：工序步骤 ----------
INSERT INTO `archive_step` (archive_id, seq, title, content) VALUES
    (1, 1, '起稿', '按题材在白纸上绘制样稿，确定构图疏密与黑白关系，剪纸讲究“千剪不断、万剪不落”。'),
    (1, 2, '闷纸', '将宣纸与样稿叠合喷水闷润，使多层纸紧密贴合，便于一次刻出多张。'),
    (1, 3, '刻制', '以阴刻为主，刀走纸转，先刻细部后刻大块，注意留连丝与断口分布。'),
    (1, 4, '点染', '用毛笔蘸品色分次点染，先浅后深，阴干后再补第二遍色，形成浓艳层次。'),
    (1, 5, '装裱', '压平去皱，托纸装框，避免受潮褪色。'),

    (2, 1, '选纸', '选用薄而韧的宣纸或蜡光纸，纸性决定线条能否细而不破。'),
    (2, 2, '构图', '以折枝花卉与蝶鸟为主，讲究留白与呼应，先定主线再添辅枝。'),
    (2, 3, '剪制', '一剪到底，转角处剪口要尖，长线条要求力度均匀不断线。'),
    (2, 4, '修整', '对照样稿修去毛刺，检查对称与疏密，必要时补剪细部。'),
    (2, 5, '压平装裱', '夹入吸水纸压平，再托底装框。'),

    (3, 1, '设计纹样', '依据民俗题材确定吉祥寓意，如虎镇宅、莲生贵子。'),
    (3, 2, '铜衬备料', '将铜箔衬于纸背或局部嵌入，形成金光与红纸的强对比。'),
    (3, 3, '凿刻', '以铜凿配合木槌沿纹样敲击，形成点线肌理，刀口要齐整。'),
    (3, 4, '拼贴', '按色块分层拼贴，先深后浅，保证边缘不翘。'),
    (3, 5, '压制定型', '重物压平定型，防止铜箔氧化起翘。'),

    (4, 1, '上绷', '将底料绷于绣架，经纬拉直，张力均匀，避免绣面起皱。'),
    (4, 2, '描稿', '用淡墨或水溶笔将图样描于底料，线条要轻，便于覆盖。'),
    (4, 3, '劈丝', '将一根丝线劈成若干细丝，最细可达丝线的十六分之一。'),
    (4, 4, '施针', '按物象结构选针法，平绣打底、套针过渡、施针表现毛羽。'),
    (4, 5, '落绷装裱', '绣毕落绷，去污熨平，托纸装框，双面绣需同时整理正反两面。'),

    (5, 1, '设计画稿', '以狮虎、山水为主要题材，画稿强调骨骼与毛色层次。'),
    (5, 2, '配线', '按明暗关系配十余种色阶丝线，保证过渡自然。'),
    (5, 3, '鬅毛针', '用长短不一的针脚表现毛发的蓬松与走向，是湘绣狮虎的关键。'),
    (5, 4, '混针调整', '以混针衔接色块，弱化针脚痕迹，增强立体感。'),
    (5, 5, '整理装裱', '修剪线头，熨烫平整，装框保护。'),

    (6, 1, '上绷描样', '底料上绷后描出鲤鱼与芙蓉轮廓，注意鱼身转折。'),
    (6, 2, '分层铺色', '先用晕针铺大色块，再做深浅过渡。'),
    (6, 3, '晕针过渡', '以长短针交替施绣，使色彩自然晕散，无明显接缝。'),
    (6, 4, '点睛提神', '刻画鱼眼与鳞片高光，提升通透感。'),
    (6, 5, '装裱成幅', '落绷整理，托底装框。');
