package com.chengyi.bootstrap;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.dto.CheckInRequest;
import com.chengyi.dto.CourseQuizUpsertRequest;
import com.chengyi.dto.FavoriteFolderRequest;
import com.chengyi.dto.FavoriteFolderVO;
import com.chengyi.dto.FavoriteVO;
import com.chengyi.dto.QuizQuestionRequest;
import com.chengyi.entity.Answer;
import com.chengyi.entity.Archive;
import com.chengyi.entity.BookingSlot;
import com.chengyi.entity.Course;
import com.chengyi.entity.CourseChapter;
import com.chengyi.entity.CuratedCollection;
import com.chengyi.entity.CuratedCollectionItem;
import com.chengyi.entity.HeritageEvent;
import com.chengyi.entity.LearningPath;
import com.chengyi.entity.LearningPathNode;
import com.chengyi.entity.MasterApplication;
import com.chengyi.entity.Post;
import com.chengyi.entity.Question;
import com.chengyi.entity.User;
import com.chengyi.entity.Work;
import com.chengyi.mapper.AnswerMapper;
import com.chengyi.mapper.ArchiveMapper;
import com.chengyi.mapper.BookingSlotMapper;
import com.chengyi.mapper.CourseChapterMapper;
import com.chengyi.mapper.CourseMapper;
import com.chengyi.mapper.CuratedCollectionItemMapper;
import com.chengyi.mapper.CuratedCollectionMapper;
import com.chengyi.mapper.HeritageEventMapper;
import com.chengyi.mapper.LearningPathMapper;
import com.chengyi.mapper.LearningPathNodeMapper;
import com.chengyi.mapper.MasterApplicationMapper;
import com.chengyi.mapper.PostMapper;
import com.chengyi.mapper.QuestionMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.mapper.WorkMapper;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * DemoDataInitializer —— 演示环境全站幂等种子数据初始化
 * 作用：首次启动时补齐三角色演示账号、3 位认证传承人、6 件馆藏级公开作品、4 门多章节课程、
 * 专题策展、学习路径、文化日历、问答社区、社区动态与预约时段，保证答辩演示即开即用且不破坏 Flyway 校验和。
 */
@Slf4j
@Component
@Profile("demo")
public class DemoDataInitializer implements CommandLineRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final CourseMapper courseMapper;
    private final CourseChapterMapper chapterMapper;
    private final ArchiveMapper archiveMapper;
    private final MasterApplicationMapper masterApplicationMapper;
    private final WorkMapper workMapper;
    private final PostMapper postMapper;
    private final CuratedCollectionMapper curatedCollectionMapper;
    private final CuratedCollectionItemMapper curatedCollectionItemMapper;
    private final LearningPathMapper learningPathMapper;
    private final LearningPathNodeMapper learningPathNodeMapper;
    private final HeritageEventMapper heritageEventMapper;
    private final QuestionMapper questionMapper;
    private final AnswerMapper answerMapper;
    private final BookingSlotMapper bookingSlotMapper;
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
                               ArchiveMapper archiveMapper,
                               MasterApplicationMapper masterApplicationMapper,
                               WorkMapper workMapper,
                               PostMapper postMapper,
                               CuratedCollectionMapper curatedCollectionMapper,
                               CuratedCollectionItemMapper curatedCollectionItemMapper,
                               LearningPathMapper learningPathMapper,
                               LearningPathNodeMapper learningPathNodeMapper,
                               HeritageEventMapper heritageEventMapper,
                               QuestionMapper questionMapper,
                               AnswerMapper answerMapper,
                               BookingSlotMapper bookingSlotMapper,
                               InteractionService interactionService,
                               SearchHistoryService searchHistoryService,
                               LearningCheckInService learningCheckInService,
                               CourseQuizService courseQuizService,
                               @Value("${app.storage.dir:./data/uploads}") String storageDir) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.courseMapper = courseMapper;
        this.chapterMapper = chapterMapper;
        this.archiveMapper = archiveMapper;
        this.masterApplicationMapper = masterApplicationMapper;
        this.workMapper = workMapper;
        this.postMapper = postMapper;
        this.curatedCollectionMapper = curatedCollectionMapper;
        this.curatedCollectionItemMapper = curatedCollectionItemMapper;
        this.learningPathMapper = learningPathMapper;
        this.learningPathNodeMapper = learningPathNodeMapper;
        this.heritageEventMapper = heritageEventMapper;
        this.questionMapper = questionMapper;
        this.answerMapper = answerMapper;
        this.bookingSlotMapper = bookingSlotMapper;
        this.interactionService = interactionService;
        this.searchHistoryService = searchHistoryService;
        this.learningCheckInService = learningCheckInService;
        this.courseQuizService = courseQuizService;
        this.storageDir = storageDir;
    }

    @Override
    public void run(String... args) {
        for (DemoAccounts.Seed seed : DemoAccounts.SEEDS) {
            User exist = findByPhone(seed.phone());
            if (exist == null) {
                User user = new User();
                user.setPhone(seed.phone());
                user.setPassword(passwordEncoder.encode(seed.password()));
                user.setNickname(seed.nickname());
                user.setRole(seed.role());
                user.setStatus("ACTIVE");
                userMapper.insert(user);
                log.info("已创建演示账号 {}（{}）", seed.phone(), seed.role());
            } else {
                // 密码每次启动重新生成，需同步到已存在的账号，保证登录页拿到的密码可用
                exist.setPassword(passwordEncoder.encode(seed.password()));
                userMapper.updateById(exist);
            }
        }
        DemoAccounts.SEEDS.forEach(seed ->
                log.info("演示账号 {} / {} （{}）；demo profile 禁止用于生产环境", seed.phone(), seed.password(), seed.role()));

        User admin = findByPhone("13800000000");
        User masterWang = findByPhone("13800000001");
        User learner = findByPhone("13800000002");

        Long adminId = admin != null ? admin.getId() : null;
        User masterShen = null;
        User masterLiu = null;

        if (masterWang != null) {
            masterWang.setNickname("王守义");
            masterWang.setAvatarUrl("/covers/masters/wang-shouyi.jpg");
            userMapper.updateById(masterWang);
            ensureApprovedMasterApplication(
                    masterWang.getId(),
                    "王守义",
                    "剪纸",
                    "河北省蔚县剪纸第三代传人，从事阴刻点彩与民俗纹样创作三十余年，擅长以刀代笔表现层次丰富的窗花与龙凤题材。",
                    "[\"/covers/works/work-02.jpg\",\"/covers/works/work-05.jpg\"]",
                    adminId
            );
            masterShen = ensureExtraMaster(
                    "13800000011",
                    "沈玉兰",
                    "/covers/masters/shen-yulan.jpg",
                    "刺绣",
                    "苏州吴县苏绣非遗传承人，师承传统细绣流派，精于劈丝、平绣与套针晕色，作品多次入选全国工艺美术展。",
                    "[\"/covers/works/work-01.jpg\",\"/covers/works/work-06.jpg\"]",
                    adminId
            );
            masterLiu = ensureExtraMaster(
                    "13800000012",
                    "刘桂香",
                    "/covers/masters/liu-guixiang.jpg",
                    "刺绣",
                    "深耕湘绣与蜀绣二十五年，擅以鬅毛针表现狮虎肌理，亦精于锦鲤荷韵题材的晕针与线片光感控制。",
                    "[\"/covers/works/work-03.jpg\",\"/covers/works/work-04.jpg\"]",
                    adminId
            );
            enrichArchives(masterWang.getId(), masterShen.getId(), masterLiu.getId());
        }

        if (masterWang != null && masterShen != null && masterLiu != null && learner != null) {
            seedWorks(masterWang.getId(), masterShen.getId(), masterLiu.getId(), learner.getId(), adminId);
            seedCourses(masterWang.getId(), masterShen.getId(), masterLiu.getId());
            seedPosts(learner.getId(), masterShen.getId(), masterWang.getId());
            seedCurations(adminId != null ? adminId : masterShen.getId());
            seedLearningPaths(adminId != null ? adminId : masterWang.getId());
            seedHeritageEvents();
            seedQuestionsAndAnswers(learner.getId(), masterWang.getId(), masterShen.getId(), masterLiu.getId());
            seedBookingSlots(masterWang.getId(), masterShen.getId(), masterLiu.getId());
        }

        if (learner != null) {
            seedCollectionAndSearch(learner.getId());
            seedLearningCheckIn(learner.getId());
        }

        Course demoCourse = courseMapper.selectOne(Wrappers.<Course>lambdaQuery()
                .eq(Course::getStatus, "PUBLISHED")
                .orderByAsc(Course::getId)
                .last("LIMIT 1"));
        if (masterWang != null && demoCourse != null && masterWang.getId().equals(demoCourse.getTeacherId())) {
            seedCourseQuiz(masterWang.getId(), demoCourse.getId());
        }

        seedChapterVideos();
    }

    private User findByPhone(String phone) {
        return userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getPhone, phone).last("LIMIT 1"));
    }

    private User ensureExtraMaster(String phone, String nickname, String avatarUrl,
                                   String craftType, String bio, String workUrlsJson, Long adminId) {
        User user = findByPhone(phone);
        if (user == null) {
            user = new User();
            user.setPhone(phone);
            // 非公开演示登录账号，使用随机高熵密码避免弱口令风险。
            user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            user.setNickname(nickname);
            user.setRole("MASTER");
            user.setStatus("ACTIVE");
            user.setAvatarUrl(avatarUrl);
            userMapper.insert(user);
            log.info("已创建认证传承人展示账号 {}（{}）", phone, nickname);
        } else {
            boolean dirty = false;
            if (!nickname.equals(user.getNickname())) {
                user.setNickname(nickname);
                dirty = true;
            }
            if (!avatarUrl.equals(user.getAvatarUrl())) {
                user.setAvatarUrl(avatarUrl);
                dirty = true;
            }
            if (!"MASTER".equals(user.getRole())) {
                user.setRole("MASTER");
                dirty = true;
            }
            if (dirty) {
                userMapper.updateById(user);
            }
        }
        ensureApprovedMasterApplication(user.getId(), nickname, craftType, bio, workUrlsJson, adminId);
        return user;
    }

    private void ensureApprovedMasterApplication(Long userId, String realName, String craftType,
                                                 String bio, String workUrlsJson, Long adminId) {
        Long count = masterApplicationMapper.selectCount(Wrappers.<MasterApplication>lambdaQuery()
                .eq(MasterApplication::getUserId, userId)
                .eq(MasterApplication::getStatus, "APPROVED"));
        if (count != null && count > 0) {
            return;
        }
        MasterApplication app = new MasterApplication();
        app.setUserId(userId);
        app.setRealName(realName);
        app.setCraftType(craftType);
        app.setBio(bio);
        app.setWorkUrls(workUrlsJson);
        app.setStatus("APPROVED");
        app.setReviewRemark("资料完备，技艺脉络清晰，审核通过。");
        app.setReviewedBy(adminId);
        app.setReviewedAt(LocalDateTime.now().minusDays(15));
        masterApplicationMapper.insert(app);
    }

    private void enrichArchives(Long wangId, Long shenId, Long liuId) {
        List<Archive> archives = archiveMapper.selectList(null);
        for (Archive archive : archives) {
            boolean dirty = false;
            long id = archive.getId() == null ? 0L : archive.getId();
            if (archive.getMasterId() == null) {
                if (id >= 1 && id <= 3) {
                    archive.setMasterId(wangId);
                    dirty = true;
                } else if (id == 4) {
                    archive.setMasterId(shenId);
                    dirty = true;
                } else if (id == 5 || id == 6) {
                    archive.setMasterId(liuId);
                    dirty = true;
                }
            }
            if (id == 1 && "/covers/jianzhi-baidie.jpg".equals(archive.getCoverUrl())) {
                archive.setCoverUrl("/covers/works/work-02.jpg");
                dirty = true;
            }
            if (archive.getToolsMaterial() == null || archive.getToolsMaterial().isBlank()) {
                archive.setToolsMaterial(switch ((int) id) {
                    case 1 -> "生宣纸、阴刻小刻刀、蜡盘、品色颜料、羊毫点染笔、马鬃排刷。";
                    case 2 -> "细韧宣纸、扬州尖头小剪刀、拷贝纸、平头镊子、装裱浆糊。";
                    case 3 -> "红蜡光纸、铜衬箔片、铜凿、小木槌、金银粉与白胶。";
                    case 4 -> "真丝素绉缎、桑蚕丝线（可劈至 1/16 丝）、花绷架、苏绣细针、水溶画笔。";
                    case 5 -> "厚实缎面、多股桑蚕花线、绷架、银针、硬毫描稿笔。";
                    case 6 -> "高密度真丝底缎、蜀绣光亮扁丝线、竹木绣绷、细孔绣针。";
                    default -> "传统手工底材、专用刀具或丝线及基础装裱工具。";
                });
                dirty = true;
            }
            if (dirty) {
                archiveMapper.updateById(archive);
            }
        }
    }

    private void seedWorks(Long wangId, Long shenId, Long liuId, Long learnerId, Long adminId) {
        Long count = workMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        insertWork(shenId, 4L, "牡丹春韵 · 苏绣团扇", "/covers/works/work-01.jpg",
                "MASTER_ORIGINAL", 96,
                "以素色真丝为底，采用二丝至四丝细劈丝线，运用套针与散错针表现花瓣由粉入白的自然过渡。",
                "这柄团扇历时半月余完成，起稿时特意保留右侧大面积留白，使牡丹斜枝更具宋画折枝气韵。",
                "构图疏密得当，主花重心稳固；劈丝匀细，花瓣丝理顺滑自然，光影层次极佳，仅叶尖转折处可再收紧半针以增挺拔感。",
                128, 642, adminId, now.minusDays(12));
        insertWork(wangId, 1L, "赤龙腾云 · 蔚县阴刻", "/covers/works/work-02.jpg",
                "MASTER_ORIGINAL", 94,
                "遵循蔚县传统阴刻为主、阳刻为辅刀法，龙鳞细密连贯，纸面张力饱满。",
                "样稿经三遍修订，采用上好生宣闷纸后以小刀连续剔刻，力求做到“千剪不断、万剪不落”。",
                "线条刚柔相济，龙须与云纹走势呼应紧密；阴刻留白比例考究，整体气势充沛，尾部小鳞片间距可进一步统一。",
                114, 589, adminId, now.minusDays(10));
        insertWork(liuId, 5L, "稚虎初啸 · 湘绣鬅毛针", "/covers/works/work-03.jpg",
                "MASTER_ORIGINAL", 95,
                "运用湘绣代表性鬅毛针技法绣制幼虎皮毛，毛尖自然蓬松、眼神灵动。",
                "暗底配浅缎裱框，突出光影对比。绣制虎目时换用八种灰褐过渡丝线，层层叠加出通透感。",
                "鬅毛针特征鲜明，毛流顺应骨骼肌肉方向，立体感与神韵俱佳；额头纹路深浅过渡细腻，完成度极高。",
                96, 512, adminId, now.minusDays(8));
        insertWork(liuId, 6L, "锦鲤戏荷 · 蜀绣圆屏", "/covers/works/work-04.jpg",
                "MASTER_ORIGINAL", 93,
                "以蜀绣经典的鲤鱼荷叶题材入画，运用晕针与车拧针塑造游鱼鳞片与水波光亮感。",
                "圆屏构图取对角呼应之势，两条红鲤一前一后穿行于碧绿荷叶间，寓意连年有余。",
                "双鱼动势呼应流畅，红绿补色雅致而不艳俗；丝线片面平齐光亮，荷叶叶脉转折处层次清晰，仅左下水草可略减一笔以更透气。",
                108, 476, adminId, now.minusDays(6));
        insertWork(learnerId, 2L, "喜上眉梢 · 窗花习作", "/covers/works/work-05.jpg",
                "LEARNER_PRACTICE", 89,
                "参照扬州剪纸与窗花构图完成的首次进阶练习，突出剪纸透光剪影效果。",
                "按 AI 拆招步骤分三次完成花瓣、枝干与喜鹊尾羽，贴于夕阳木窗前记录剪影层次。",
                "花卉布局饱满匀称，喜鹊展翅姿态生动；花瓣锯齿刀法整体工整，部分细枝连接处略显偏粗，下次练习可减窄约 1 毫米。",
                64, 318, adminId, now.minusDays(4));
        insertWork(learnerId, 4L, "素心白莲 · 平绣入门", "/covers/works/work-06.jpg",
                "LEARNER_PRACTICE", 87,
                "采用素白真丝与同色桑蚕丝线完成的单色平绣练习，重点打磨排针整齐度与花瓣起伏。",
                "在课程第一章指导下初次上绷，借助 AI 点评发现外层花瓣针脚密度略松，二稿后显著改善。",
                "色调素雅克制，花瓣层叠透光质感出色；中心莲蓬籽粒均匀饱满，外侧右侧两片花瓣起针略齐，可通过错针过渡提升自然度。",
                52, 264, adminId, now.minusDays(2));
        log.info("已初始化 6 件数字展厅公开作品");
    }

    private void insertWork(Long userId, Long archiveId, String title, String imageUrl, String tag,
                            int aiScore, String description, String craftStory, String aiAdvice,
                            int likeCount, int viewCount, Long adminId, LocalDateTime reviewedAt) {
        Work work = new Work();
        work.setUserId(userId);
        work.setArchiveId(archiveId);
        work.setTitle(title);
        work.setImageUrl(imageUrl);
        work.setCoverUrl(imageUrl);
        work.setTag(tag);
        work.setAiScore(aiScore);
        work.setDescription(description);
        work.setCraftStory(craftStory);
        work.setAiAdvice(aiAdvice);
        work.setStatus("APPROVED");
        work.setLikeCount(likeCount);
        work.setViewCount(viewCount);
        work.setAuditRemark("构图完整，工艺特征鲜明，准予入展。");
        work.setReviewedBy(adminId);
        work.setReviewedAt(reviewedAt);
        workMapper.insert(work);
    }

    private void seedCourses(Long wangId, Long shenId, Long liuId) {
        // 修正旧版演示课程的外链封面与英文分类
        List<Course> existingCourses = courseMapper.selectList(null);
        for (Course course : existingCourses) {
            boolean dirty = false;
            if (course.getCoverUrl() == null || course.getCoverUrl().startsWith("https://picsum.photos")) {
                course.setCoverUrl("/covers/works/work-02.jpg");
                dirty = true;
            }
            if ("PAPER_CUT".equals(course.getCraftType())) {
                course.setCraftType("剪纸");
                dirty = true;
            }
            if (dirty) {
                courseMapper.updateById(course);
            }
        }

        Long count = courseMapper.selectCount(null);
        if (count == null || count == 0) {
            insertCourseWithChapters(
                    "蔚县剪纸艺术入门",
                    "从工具认识、对折起稿到阴刻刀法与点染配色，带新手完成第一件窗花作品。",
                    "/covers/works/work-02.jpg", "剪纸", wangId, "BEGINNER", 428, 63,
                    List.of(
                            new String[]{"剪纸工具、纸性与安全握刀", "认识宣纸、蜡盘与刻刀保养要点，掌握基础运刀姿态。", "360"},
                            new String[]{"对称纹样起稿与闷纸技巧", "学习对折与团花起稿方法，避免断线与毛边。", "540"},
                            new String[]{"阴刻锯齿与点染分层实践", "完成窗花实操并结合 AI 点评修正刀口细节。", "720"}
                    )
            );
        }

        if (courseMapper.selectCount(null) < 4) {
            ensureCourseByTitle(
                    "苏绣牡丹团扇精修：劈丝与套针晕色",
                    "围绕苏绣经典折枝牡丹题材，系统拆解上绷、劈丝、套针与散错针晕色技法。",
                    "/covers/works/work-01.jpg", "刺绣", shenId, "INTERMEDIATE", 512, 88,
                    List.of(
                            new String[]{"绷架张力调节与淡墨描稿", "保证经纬平直与团扇轮廓比例准确。", "480"},
                            new String[]{"二至四丝劈丝与色阶排线", "讲解粉白过渡色线的选取与劈丝防毛躁技巧。", "660"},
                            new String[]{"套针晕色与收边整理", "塑造花瓣透亮光感并提交作品获取四维 AI 点评。", "840"}
                    )
            );
            ensureCourseByTitle(
                    "蜀绣双鲤圆屏：水草线条与晕针层次",
                    "以锦鲤荷叶为载体，研习蜀绣严谨匀整的针法结构与饱满光亮的线片质感。",
                    "/covers/works/work-04.jpg", "刺绣", liuId, "ADVANCED", 365, 54,
                    List.of(
                            new String[]{"圆屏构图与双鱼动势起稿", "把握主次留白与水波韵律。", "520"},
                            new String[]{"晕针色彩过渡与鱼鳞排布", "分步演练红橘过渡丝线的顺向铺陈。", "780"},
                            new String[]{"荷叶筋脉与整体完成度校验", "对比标准档案完成自查与传承人点评校准。", "900"}
                    )
            );
            ensureCourseByTitle(
                    "素心白莲平绣：新手第一幅绷架作品",
                    "专为零基础学员设计的单色平绣课，通过同色光影变化练稳起针、落针与密实度。",
                    "/covers/works/work-06.jpg", "刺绣", shenId, "BEGINNER", 619, 97,
                    List.of(
                            new String[]{"底缎选择与基础绣绷安装", "手把手掌握针线打结与藏线收尾。", "360"},
                            new String[]{"平绣排针密度与花瓣丝理", "通过对比常见误区避免起皱与露底。", "540"},
                            new String[]{"莲蓬打籽与 AI 复盘提升", "上传初稿获取针脚改进建议并记录二稿成长。", "600"}
                    )
            );
        }
    }

    private void ensureCourseByTitle(String title, String intro, String coverUrl, String craftType,
                                     Long teacherId, String difficulty, int viewCount, int likeCount,
                                     List<String[]> chapters) {
        Long exists = courseMapper.selectCount(Wrappers.<Course>lambdaQuery().eq(Course::getTitle, title));
        if (exists != null && exists > 0) {
            return;
        }
        insertCourseWithChapters(title, intro, coverUrl, craftType, teacherId, difficulty, viewCount, likeCount, chapters);
    }

    private void insertCourseWithChapters(String title, String intro, String coverUrl, String craftType,
                                          Long teacherId, String difficulty, int viewCount, int likeCount,
                                          List<String[]> chapters) {
        Course course = new Course();
        course.setTitle(title);
        course.setIntro(intro);
        course.setCoverUrl(coverUrl);
        course.setCraftType(craftType);
        course.setTeacherId(teacherId);
        course.setDifficulty(difficulty);
        course.setStatus("PUBLISHED");
        course.setViewCount(viewCount);
        course.setLikeCount(likeCount);
        courseMapper.insert(course);

        for (int i = 0; i < chapters.size(); i++) {
            String[] spec = chapters.get(i);
            CourseChapter ch = new CourseChapter();
            ch.setCourseId(course.getId());
            ch.setTitle(spec[0]);
            ch.setContent(spec[1]);
            ch.setDuration(Integer.parseInt(spec[2]));
            ch.setSeq(i);
            chapterMapper.insert(ch);
        }
    }

    private void seedPosts(Long learnerId, Long shenId, Long wangId) {
        Long count = postMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        insertPost(learnerId, "剪纸练习",
                "跟着王老师《蔚县剪纸》第三章完成了人生第一幅窗花，贴在阳台上透着夕阳太惊艳了！AI 点评帮我指出了左侧花瓣锯齿太宽的问题，明天再刻一张二稿对比看看。",
                "[\"/covers/works/work-05.jpg\"]", 42, 6, 215L, now.minusDays(2));
        insertPost(learnerId, "AI点评心得",
                "把素心白莲平绣上传到 AI 工坊做四维评分，构图和完成度都过了 20 分，唯独工艺特征提示外层花瓣过渡略硬。顺手记下经验：单色绣最吃丝线走向，宁慢勿乱。",
                "[\"/covers/works/work-06.jpg\"]", 31, 4, 184L, now.minusDays(1));
        insertPost(shenId, "苏绣针法",
                "最近不少学员问起团扇劈丝怎么不毛躁。其实关键在手温与湿度：劈丝前用微润毛巾轻压指腹，抽丝时顺着自然捻度垂直拉直，丝面就能平如水面。",
                "[\"/covers/works/work-01.jpg\"]", 78, 11, 412L, now.minusHours(10));
        // 顺带确保王守义名下有可检索动态
        insertPost(wangId, "剪纸练习",
                "新学员刻龙鳞与锯齿纹时常爱用力过猛导致纸裂，秘诀是“刀立七分、纸随刃转”，宁可轻切两遍，不要一刀死压。",
                "[\"/covers/works/work-02.jpg\"]", 56, 8, 309L, now.minusDays(4));
        log.info("已初始化 4 条社区精选动态");
    }

    private void insertPost(Long userId, String topic, String content, String imageUrlsJson,
                            int likeCount, int commentCount, long viewCount, LocalDateTime createdAt) {
        Post post = new Post();
        post.setUserId(userId);
        post.setTopic(topic);
        post.setContent(content);
        post.setImageUrls(imageUrlsJson);
        post.setStatus("PUBLISHED");
        post.setLikeCount(likeCount);
        post.setCommentCount(commentCount);
        post.setViewCount(viewCount);
        post.setCreatedAt(createdAt);
        postMapper.insert(post);
    }

    private void seedCurations(Long ownerId) {
        Long count = curatedCollectionMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        List<Work> works = workMapper.selectList(Wrappers.<Work>lambdaQuery()
                .eq(Work::getStatus, "APPROVED")
                .orderByAsc(Work::getId));
        if (works.size() < 4) {
            return;
        }

        CuratedCollection c1 = new CuratedCollection();
        c1.setOwnerId(ownerId);
        c1.setTitle("东方针艺：从平绣到鬅毛针");
        c1.setDescription("精选苏绣、湘绣与蜀绣代表作与学员习作，观察丝线如何用光影与针向描绘生命质感。");
        c1.setCoverUrl("/covers/works/work-01.jpg");
        c1.setStatus("PUBLISHED");
        c1.setPublishedAt(LocalDateTime.now().minusDays(7));
        curatedCollectionMapper.insert(c1);

        insertCurationItem(c1.getId(), works.get(0).getId(), "团扇折枝牡丹，二丝劈丝与留白构图的典范。", 1);
        insertCurationItem(c1.getId(), works.get(2).getId(), "湘绣鬅毛针代表，幼虎毛发层次逼真。", 2);
        insertCurationItem(c1.getId(), works.get(3).getId(), "蜀绣圆屏双鲤，呈现水光丝片质感。", 3);
        if (works.size() >= 6) {
            insertCurationItem(c1.getId(), works.get(5).getId(), "单色白莲入门练习，适合对照校验针脚密度。", 4);
        }

        CuratedCollection c2 = new CuratedCollection();
        c2.setOwnerId(ownerId);
        c2.setTitle("纸上春秋：南北剪纸刀法巡礼");
        c2.setDescription("从蔚县阴刻龙纹到扬州清秀窗花，在红纸与光影之间体会中国民间剪纸的刀剪之美。");
        c2.setCoverUrl("/covers/works/work-02.jpg");
        c2.setStatus("PUBLISHED");
        c2.setPublishedAt(LocalDateTime.now().minusDays(5));
        curatedCollectionMapper.insert(c2);

        insertCurationItem(c2.getId(), works.get(1).getId(), "蔚县传统阴刻点彩前稿，龙须连绵不断。", 1);
        if (works.size() >= 5) {
            insertCurationItem(c2.getId(), works.get(4).getId(), "夕阳透光窗花习作，展现极佳剪影关系。", 2);
        }
        log.info("已初始化 2 个专题策展");
    }

    private void insertCurationItem(Long collectionId, Long workId, String note, int sortOrder) {
        CuratedCollectionItem item = new CuratedCollectionItem();
        item.setCollectionId(collectionId);
        item.setWorkId(workId);
        item.setNote(note);
        item.setSortOrder(sortOrder);
        curatedCollectionItemMapper.insert(item);
    }

    private void seedLearningPaths(Long creatorId) {
        Long count = learningPathMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        List<Course> courses = courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                .eq(Course::getStatus, "PUBLISHED")
                .orderByAsc(Course::getId));
        if (courses.isEmpty()) {
            return;
        }

        Course paperCourse = courses.stream().filter(c -> c.getTitle().contains("剪纸")).findFirst().orElse(courses.get(0));
        Course lotusCourse = courses.stream().filter(c -> c.getTitle().contains("白莲")).findFirst().orElse(courses.get(0));
        Course peonyCourse = courses.stream().filter(c -> c.getTitle().contains("牡丹")).findFirst().orElse(courses.get(0));
        Course carpCourse = courses.stream().filter(c -> c.getTitle().contains("双鲤")).findFirst().orElse(courses.get(0));

        LearningPath p1 = new LearningPath();
        p1.setTitle("零基础剪纸进阶路线");
        p1.setDescription("从握刀纸性与对称折法起步，过渡到阴刻细部与点染着色，最后结合 AI 工坊完成独立创作。");
        p1.setCreatedBy(creatorId);
        learningPathMapper.insert(p1);

        LearningPathNode p1n1 = insertPathNode(p1.getId(), paperCourse.getId(), "第一阶 · 工具与基础刀法", "认识生宣、蜡盘与小刻刀，练稳直线与曲线切口。", null, 1);
        insertPathNode(p1.getId(), paperCourse.getId(), "第二阶 · 窗花实操与 AI 复盘", "剪出完整对称窗花并上传 AI 点评修正疏密问题。", p1n1.getId(), 2);

        LearningPath p2 = new LearningPath();
        p2.setTitle("江南苏绣从入门到团扇创作");
        p2.setDescription("循序渐进掌握上绷平绣、劈丝晕色到圆屏进阶构图，打牢四大名绣基础功。");
        p2.setCreatedBy(creatorId);
        learningPathMapper.insert(p2);

        LearningPathNode p2n1 = insertPathNode(p2.getId(), lotusCourse.getId(), "入门 · 素心白莲平绣", "练习单色排针密实度与丝理平齐。", null, 1);
        LearningPathNode p2n2 = insertPathNode(p2.getId(), peonyCourse.getId(), "进阶 · 牡丹团扇晕色", "掌握二至四丝劈丝与套针粉白过渡。", p2n1.getId(), 2);
        insertPathNode(p2.getId(), carpCourse.getId(), "精通 · 双鲤圆屏综合创作", "融会贯通构图留白与蜀绣光亮晕针技巧。", p2n2.getId(), 3);
        log.info("已初始化 2 条学习路径");
    }

    private LearningPathNode insertPathNode(Long pathId, Long courseId, String title,
                                            String description, Long prerequisiteId, int seq) {
        LearningPathNode node = new LearningPathNode();
        node.setPathId(pathId);
        node.setCourseId(courseId);
        node.setTitle(title);
        node.setDescription(description);
        node.setPrerequisiteId(prerequisiteId);
        node.setSeq(seq);
        learningPathNodeMapper.insert(node);
        return node;
    }

    private void seedHeritageEvents() {
        Long count = heritageEventMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        LocalDate today = LocalDate.now();
        insertEvent("江南丝韵：当代苏绣与 AI 纹样特展", today.plusDays(3), "EXHIBITION",
                "苏州非遗数字美术馆", "/covers/works/work-01.jpg",
                "集中展出传统苏绣团扇原作与智谱 CogView 辅助生成的创新纹样草图，呈现传统技艺的数字新生。");
        insertEvent("周末公益工坊：蔚县剪纸阴刻入门", today.plusDays(9), "WORKSHOP",
                "承艺线上直播工坊", "/covers/works/work-02.jpg",
                "由王守义老师现场示范起稿、闷纸与阴刻基础刀法，支持学员上传随堂练习获取实时 AI 点评。");
        insertEvent("迎春非遗窗花民俗雅集", today.plusDays(16), "FESTIVAL",
                "河北蔚县剪纸博物馆", "/covers/works/work-05.jpg",
                "汇集北方窗花与南国铜衬剪纸精品，现场开设剪纸互动摊位与年画纹样拓印体验。");
        insertEvent("青年非遗传承人授证与拜师仪式", today.plusDays(24), "CEREMONY",
                "承艺学术报告厅", "/covers/works/work-04.jpg",
                "面向完成进阶学习路径与考核的优秀学员颁发结业认证，并邀请认证传承人开展作品点拨。");
        log.info("已初始化 4 场文化日历活动");
    }

    private void insertEvent(String title, LocalDate date, String category,
                             String location, String coverUrl, String description) {
        HeritageEvent event = new HeritageEvent();
        event.setTitle(title);
        event.setEventDate(date);
        event.setCategory(category);
        event.setLocation(location);
        event.setCoverUrl(coverUrl);
        event.setDescription(description);
        event.setStatus("PUBLISHED");
        heritageEventMapper.insert(event);
    }

    private void seedQuestionsAndAnswers(Long learnerId, Long wangId, Long shenId, Long liuId) {
        Long count = questionMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        Question q1 = insertQuestion(learnerId, "苏绣劈丝时丝线总是打结起毛怎么办？",
                "最近在绣牡丹团扇，想把一根线劈成四丝，但抽拉时总是缠在一起起毛，影响花瓣光泽，请教老师们有什么诀窍？",
                "刺绣", "RESOLVED", 168, 12);
        insertAnswer(q1.getId(), shenId,
                "劈丝前注意三点：第一，先洗手并用干毛巾擦净，指腹太干或有倒刺最易挂丝；第二，每根线先取 45–50 厘米为宜，过长极易打结；第三，劈开后轻抖一下让丝线自然顺直，再穿针施绣，光泽感会立刻不一样。",
                1, 29);

        Question q2 = insertQuestion(learnerId, "蔚县剪纸阴刻锯齿怎么刻得细而不裂？",
                "尝试刻龙头周围的细锯齿，转角处宣纸总是被刀锋带破，是不是我用的纸太薄了？",
                "剪纸", "RESOLVED", 132, 9);
        insertAnswer(q2.getId(), wangId,
                "不是纸薄，而是闷纸湿度与下刀角度的问题。刻前把宣纸叠好喷极细水雾压紧（微微潮润不渗水），刀尖垂直蜡盘下刀、转角略抬刃口再旋纸，锯齿就会又利落又不断。",
                1, 21);

        Question q3 = insertQuestion(learnerId, "使用 AI 四维点评时怎样拍照评分更准确？",
                "想用 AI 工坊记录自己的阶段练习进步，请问拍照角度、光线和背景有什么推荐标准？",
                "AI工坊", "RESOLVED", 204, 17);
        insertAnswer(q3.getId(), liuId,
                "建议尽量垂直正拍作品全貌，放在素色深灰或米白背景上避免杂物干扰；使用柔和自然侧光，避免强反光盖住丝线纹理与剪纸刀口。同一件作品初稿和二稿尽量保持相同构图与光线，版本对比结果最有参考价值。",
                1, 34);
        log.info("已初始化 3 组问答社区精选问答");
    }

    private Question insertQuestion(Long userId, String title, String content, String category,
                                    String status, int viewCount, int likeCount) {
        Question q = new Question();
        q.setUserId(userId);
        q.setTitle(title);
        q.setContent(content);
        q.setCategory(category);
        q.setStatus(status);
        q.setViewCount(viewCount);
        q.setAnswerCount(1);
        q.setLikeCount(likeCount);
        questionMapper.insert(q);
        return q;
    }

    private void insertAnswer(Long questionId, Long userId, String content, int isAccepted, int likeCount) {
        Answer a = new Answer();
        a.setQuestionId(questionId);
        a.setUserId(userId);
        a.setContent(content);
        a.setIsAccepted(isAccepted);
        a.setLikeCount(likeCount);
        answerMapper.insert(a);
    }

    private void seedBookingSlots(Long wangId, Long shenId, Long liuId) {
        Long count = bookingSlotMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        LocalDate today = LocalDate.now();
        insertSlot(wangId, today.plusDays(2), LocalTime.of(10, 0), LocalTime.of(11, 30), 3);
        insertSlot(wangId, today.plusDays(5), LocalTime.of(14, 30), LocalTime.of(16, 0), 3);
        insertSlot(shenId, today.plusDays(3), LocalTime.of(14, 0), LocalTime.of(15, 30), 3);
        insertSlot(shenId, today.plusDays(6), LocalTime.of(10, 0), LocalTime.of(11, 30), 3);
        insertSlot(liuId, today.plusDays(4), LocalTime.of(15, 0), LocalTime.of(16, 30), 3);
        insertSlot(liuId, today.plusDays(7), LocalTime.of(19, 0), LocalTime.of(20, 30), 3);
        log.info("已初始化 6 个传承人预约时段");
    }

    private void insertSlot(Long masterId, LocalDate date, LocalTime start, LocalTime end, int capacity) {
        BookingSlot slot = new BookingSlot();
        slot.setMasterUserId(masterId);
        slot.setSlotDate(date);
        slot.setStartTime(start);
        slot.setEndTime(end);
        slot.setCapacity(capacity);
        slot.setBooked(0);
        bookingSlotMapper.insert(slot);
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
