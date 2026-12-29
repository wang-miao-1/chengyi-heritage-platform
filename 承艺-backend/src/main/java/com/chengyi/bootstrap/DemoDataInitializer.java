package com.chengyi.bootstrap;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.dto.CheckInRequest;
import com.chengyi.dto.CourseQuizUpsertRequest;
import com.chengyi.dto.FavoriteFolderRequest;
import com.chengyi.dto.FavoriteFolderVO;
import com.chengyi.dto.FavoriteVO;
import com.chengyi.dto.QuizQuestionRequest;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.User;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.CurrentUser;
import com.chengyi.service.CourseQuizService;
import com.chengyi.service.InteractionService;
import com.chengyi.service.LearningCheckInService;
import com.chengyi.service.SearchHistoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * DemoDataInitializer —— 演示账号初始化
 * 作用：首次启动时补齐三角色演示账号，方便答辩演示与权限用例测试；已存在则跳过
 */
@Slf4j
@Component
@Profile("demo")
public class DemoDataInitializer implements CommandLineRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final InteractionService interactionService;
    private final SearchHistoryService searchHistoryService;
    private final LearningCheckInService learningCheckInService;
    private final CourseQuizService courseQuizService;
    private final String storageDir;

    /** 课程标题关键词 → 本地演示视频（data/uploads/videos 下，CC BY 3.0 素材） */
    private static final List<String[]> DEMO_VIDEOS = List.of(
            new String[]{"团扇", "tuanshan-liangjilan.webm"},
            new String[]{"蔚县", "jianzhi-daren.webm"},
            new String[]{"剪纸", "jianzhi-donghua.webm"},
            new String[]{"双面绣", "cixiu-mianzhao.webm"},
            new String[]{"苏绣", "jingxiu-liangshuping.webm"},
            new String[]{"湘绣", "jingxiu-liangshuping.webm"}
    );

    public DemoDataInitializer(UserMapper userMapper,
                               PasswordEncoder passwordEncoder,
                               CourseMapper courseMapper,
                               CourseChapterMapper chapterMapper,
                               InteractionService interactionService,
                               SearchHistoryService searchHistoryService,
                               LearningCheckInService learningCheckInService,
                               CourseQuizService courseQuizService,
                               @Value("${app.storage.dir:./data/uploads}") String storageDir) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.interactionService = interactionService;
        this.searchHistoryService = searchHistoryService;
        this.learningCheckInService = learningCheckInService;
        this.courseQuizService = courseQuizService;
        this.storageDir = storageDir;
    }

    @Override
    public void run(String... args) {
        for (DemoAccounts.Seed seed : DemoAccounts.SEEDS) {
            User exist = userMapper.selectOne(
                    Wrappers.<User>lambdaQuery().eq(User::getPhone, seed.phone()).last("LIMIT 1"));
            if (exist == null) {
                User user = new User();
                user.setPhone(seed.phone());
                user.setPassword(passwordEncoder.encode(seed.password()));
                user.setNickname(seed.nickname());
                user.setRole(seed.role());
                user.setStatus("ACTIVE");
                userMapper.insert(user);
                log.info("已创建演示账号 {}（{}）", seed.phone(), seed.role());
            }
            else {
                // 密码每次启动重新生成，需同步到已存在的账号，保证登录页拿到的密码可用
                exist.setPassword(passwordEncoder.encode(seed.password()));
                userMapper.updateById(exist);
            }
        }
        DemoAccounts.SEEDS.forEach(seed ->
                log.info("演示账号 {} / {} （{}）；demo profile 禁止用于生产环境", seed.phone(), seed.password(), seed.role()));

        // 演示课程（MASTER 账号创建的剪纸入门课）
        Long courseCount = courseMapper.selectCount(null);
        if (courseCount == null || courseCount == 0) {
            User master = userMapper.selectOne(
                    Wrappers.<User>lambdaQuery().eq(User::getPhone, "13800000001").last("LIMIT 1"));
            if (master != null) {
                Course course = new Course();
                course.setTitle("剪纸艺术入门");
                course.setIntro("从零开始学习中国传统剪纸，掌握基础纹样与对称技法");
                course.setCoverUrl("https://picsum.photos/seed/paper-cut/400/240");
                course.setCraftType("PAPER_CUT");
                course.setTeacherId(master.getId());
                course.setDifficulty("BEGINNER");
                course.setStatus("PUBLISHED");
                course.setViewCount(0);
                course.setLikeCount(0);
                courseMapper.insert(course);

                CourseChapter ch1 = new CourseChapter();
                ch1.setCourseId(course.getId());
                ch1.setTitle("剪纸工具与材料");
                ch1.setDuration(300);
                ch1.setContent("介绍剪纸所需的剪刀、彩纸、垫板等基础工具");
                ch1.setSeq(0);
                chapterMapper.insert(ch1);

                CourseChapter ch2 = new CourseChapter();
                ch2.setCourseId(course.getId());
                ch2.setTitle("对称纹样剪法");
                ch2.setDuration(600);
                ch2.setContent("学习对折剪法，剪出双喜、团花等对称图案");
                ch2.setSeq(1);
                chapterMapper.insert(ch2);

                log.info("已创建演示课程：剪纸艺术入门（{}个章节）", 2);
            }
        }

        User learner = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getPhone, "13800000002").last("LIMIT 1"));
        if (learner != null) {
            seedCollectionAndSearch(learner.getId());
            seedLearningCheckIn(learner.getId());
        }

        User master = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getPhone, "13800000001").last("LIMIT 1"));
        Course demoCourse = courseMapper.selectOne(Wrappers.<Course>lambdaQuery()
                .eq(Course::getStatus, "PUBLISHED")
                .orderByAsc(Course::getId)
                .last("LIMIT 1"));
        if (master != null && demoCourse != null && master.getId().equals(demoCourse.getTeacherId())) {
            seedCourseQuiz(master.getId(), demoCourse.getId());
        }

        seedChapterVideos();
    }

    /**
     * 演示视频注入：给还没有视频的课程章节补上本地非遗题材演示视频。
     * 视频文件位于 data/uploads/videos，由 WebMvcConfig 映射为 /api/media/videos/** 公开资源。
     */
    private void seedChapterVideos() {
        Path videoDir = Paths.get(storageDir, "videos").toAbsolutePath().normalize();
        if (!Files.isDirectory(videoDir)) {
            return;
        }
        int filled = 0;
        for (Course course : courseMapper.selectList(null)) {
            String fileName = matchDemoVideo(course.getTitle());
            if (fileName == null || !Files.isRegularFile(videoDir.resolve(fileName))) {
                continue;
            }
            String url = "/api/media/videos/" + fileName;
            List<CourseChapter> chapters = chapterMapper.selectList(Wrappers.<CourseChapter>lambdaQuery()
                    .eq(CourseChapter::getCourseId, course.getId())
                    .orderByAsc(CourseChapter::getSeq));
            for (CourseChapter chapter : chapters) {
                if (chapter.getVideoUrl() != null && !chapter.getVideoUrl().isBlank()) {
                    continue;
                }
                chapter.setVideoUrl(url);
                chapterMapper.updateById(chapter);
                filled++;
            }
        }
        if (filled > 0) {
            log.info("已为 {} 个课程章节补充演示视频", filled);
        }
    }

    private String matchDemoVideo(String courseTitle) {
        if (courseTitle == null) {
            return null;
        }
        for (String[] item : DEMO_VIDEOS) {
            if (courseTitle.contains(item[0])) {
                return item[1];
            }
        }
        return null;
    }

    private void seedCourseQuiz(Long masterId, Long courseId) {
        CurrentUser master = new CurrentUser(masterId, "MASTER");
        if (courseQuizService.managedQuiz(courseId, master) != null) {
            return;
        }
        courseQuizService.upsertManagedQuiz(courseId, new CourseQuizUpsertRequest(
                "剪纸基础小测", 60, "PUBLISHED",
                List.of(
                        new QuizQuestionRequest(null, "SINGLE", "剪纸中最常用的对称折法是？",
                                List.of("对折", "卷折", "揉折", "压折"), List.of("对折"),
                                "对折后剪裁可得到左右对称的纹样。"),
                        new QuizQuestionRequest(null, "TRUE_FALSE", "剪纸只能使用红色纸张。",
                                List.of("正确", "错误"), List.of("错误"),
                                "剪纸可使用多种颜色的纸张，颜色并非限制。")
                )
        ), master);
        log.info("已创建演示课程测验：剪纸基础小测（2 题）");
    }

    private void seedCollectionAndSearch(Long learnerId) {
        if (interactionService.favoriteFolders(learnerId).isEmpty()) {
            FavoriteFolderVO folder = interactionService.createFavoriteFolder(
                    learnerId, new FavoriteFolderRequest("我的非遗灵感"));
            List<Long> favoriteIds = interactionService.myFavorites(learnerId, null).stream()
                    .limit(2)
                    .map(FavoriteVO::id)
                    .toList();
            if (!favoriteIds.isEmpty()) {
                interactionService.moveFavorites(learnerId, favoriteIds, folder.id());
            }
        }
        if (searchHistoryService.history(learnerId).isEmpty()) {
            searchHistoryService.record(learnerId, "剪纸");
            searchHistoryService.record(learnerId, "对称纹样");
            searchHistoryService.record(learnerId, "刺绣");
        }
    }

    private void seedLearningCheckIn(Long learnerId) {
        Course course = courseMapper.selectOne(Wrappers.<Course>lambdaQuery()
                .eq(Course::getStatus, "PUBLISHED")
                .orderByAsc(Course::getId)
                .last("LIMIT 1"));
        if (course == null || !learningCheckInService.history(learnerId, course.getId(), null).isEmpty()) {
            return;
        }
        CourseChapter chapter = chapterMapper.selectOne(Wrappers.<CourseChapter>lambdaQuery()
                .eq(CourseChapter::getCourseId, course.getId())
                .orderByAsc(CourseChapter::getSeq)
                .last("LIMIT 1"));
        if (chapter != null) {
            learningCheckInService.checkIn(learnerId,
                    new CheckInRequest(course.getId(), chapter.getId(), 30, "已完成演示课程首次学习打卡"));
        }
    }
}
