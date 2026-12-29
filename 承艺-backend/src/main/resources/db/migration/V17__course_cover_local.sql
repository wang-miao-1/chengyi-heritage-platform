-- 课程封面改为本地素材，避免演示环境依赖外部图片服务
UPDATE course SET cover_url = '/covers/jianzhi-baidie.jpg' WHERE id = 1;
