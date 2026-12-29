-- 为苏绣、湘绣、蜀绣补充独立封面，避免三条档案共用同一张图
UPDATE archive SET cover_url = '/covers/suxiu-mao_1.jpg' WHERE id = 4;
UPDATE archive SET cover_url = '/covers/xiangxiu-hu_1.jpg' WHERE id = 5;
UPDATE archive SET cover_url = '/covers/shuxiu-xiongmao_1.jpg' WHERE id = 6;
