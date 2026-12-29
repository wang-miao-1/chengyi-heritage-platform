-- 课程门类与档案保持同一套分类（剪纸 / 刺绣），修复筛选点击无结果
UPDATE `course` SET `craft_type` = '剪纸' WHERE `craft_type` IN ('PAPER_CUT', 'paper_cut');
UPDATE `course` SET `craft_type` = '刺绣' WHERE `craft_type` IN ('苏绣', '湘绣', '蜀绣', 'SU_XIU', 'XIANG_XIU', 'SHU_XIU');
