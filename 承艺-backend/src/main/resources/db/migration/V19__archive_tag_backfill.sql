-- V19：为历史档案补齐工艺标签，保证档案标签筛选有真实数据可命中
UPDATE `archive` SET `tags` = '剪纸'
WHERE `craft_type` = '剪纸' AND (`tags` IS NULL OR TRIM(`tags`) = '');

UPDATE `archive` SET `tags` = '刺绣'
WHERE `craft_type` = '刺绣' AND (`tags` IS NULL OR TRIM(`tags`) = '');
