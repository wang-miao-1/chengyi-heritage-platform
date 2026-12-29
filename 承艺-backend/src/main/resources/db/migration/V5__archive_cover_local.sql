-- V5：档案封面改为本地静态资源
-- 原因：原封面使用外链图片接口，浏览器因 ORB 策略拦截（ERR_BLOCKED_BY_ORB），
--      导致列表与首页全部显示破图。改为前端 public/covers 下的本地文件，离线可用。
-- 说明：当前仅有 3 张本地素材，剪纸类复用两张、刺绣类复用一张；
--      后续有更贴合的实拍图时，直接把同名文件覆盖到 承艺-frontend/public/covers 即可。

UPDATE archive SET cover_url = '/covers/jianzhi-baidie.jpg' WHERE id IN (1, 2);
UPDATE archive SET cover_url = '/covers/jianzhi-laohu.jpg'   WHERE id = 3;
UPDATE archive SET cover_url = '/covers/cixiu-ximei.jpg'     WHERE id IN (4, 5, 6);
