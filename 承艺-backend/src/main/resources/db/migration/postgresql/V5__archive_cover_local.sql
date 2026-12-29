-- 档案封面切换为本地静态资源。

UPDATE archive SET cover_url = '/covers/jianzhi-baidie.jpg' WHERE id IN (1, 2);
UPDATE archive SET cover_url = '/covers/jianzhi-laohu.jpg' WHERE id = 3;
UPDATE archive SET cover_url = '/covers/cixiu-ximei.jpg' WHERE id IN (4, 5, 6);
