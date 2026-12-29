import { createRouter, createWebHistory } from 'vue-router'

// 路由表：P0 页面先全部登记，页面内部再逐步补真实数据
const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: () => import('@/layouts/DefaultLayout.vue'),
      children: [
        { path: '', name: 'home', component: () => import('@/pages/Home.vue'), meta: { title: '首页' } },
        { path: 'login', name: 'login', component: () => import('@/pages/Login.vue'), meta: { title: '登录' } },
        { path: 'archives', name: 'archives', component: () => import('@/pages/Archives.vue'), meta: { title: '非遗档案' } },
        {
          path: 'archives/:id',
          name: 'archive-detail',
          component: () => import('@/pages/ArchiveDetail.vue'),
          meta: { title: '档案详情' },
        },
        { path: 'studio', name: 'studio', component: () => import('@/pages/Studio.vue'), meta: { title: 'AI 工坊' } },
        { path: 'gallery', name: 'gallery', component: () => import('@/pages/Gallery.vue'), meta: { title: '数字展厅' } },
        {
          path: 'gallery/:id',
          name: 'work-detail',
          component: () => import('@/pages/WorkDetail.vue'),
          meta: { title: '作品详情' },
        },
        {
          path: 'portfolio/:id',
          name: 'portfolio',
          component: () => import('@/pages/Portfolio.vue'),
          meta: { title: '成长档案' },
        },
        {
          path: 'me',
          name: 'me',
          component: () => import('@/pages/Me.vue'),
          meta: { title: '个人中心', requiresAuth: true },
        },
        {
          path: 'notifications',
          name: 'notifications',
          component: () => import('@/pages/Notifications.vue'),
          meta: { title: '站内消息', requiresAuth: true },
        },
        {
          path: 'reports/mine',
          name: 'my-reports',
          component: () => import('@/pages/MyReports.vue'),
          meta: { title: '我的举报', requiresAuth: true },
        },
        {
          path: 'growth-report',
          name: 'growth-report',
          component: () => import('@/pages/GrowthReport.vue'),
          meta: { title: '个人成长报告', requiresAuth: true },
        },
        {
          path: 'learning/plans',
          name: 'learning-plans',
          component: () => import('@/pages/LearningPlans.vue'),
          meta: { title: '学习计划', requiresAuth: true },
        },
        {
          path: 'learning/wrong-questions',
          name: 'wrong-questions',
          component: () => import('@/pages/WrongQuestions.vue'),
          meta: { title: '错题本', requiresAuth: true },
        },
        {
          path: 'appeals/mine',
          name: 'my-appeals',
          component: () => import('@/pages/MyAppeals.vue'),
          meta: { title: '我的申诉', requiresAuth: true },
        },
        {
          path: 'curations',
          name: 'curations',
          component: () => import('@/pages/Curations.vue'),
          meta: { title: '专题策展' },
        },
        {
          path: 'curations/mine',
          name: 'my-curations',
          component: () => import('@/pages/MyCurations.vue'),
          meta: { title: '我的策展', requiresAuth: true },
        },
        {
          path: 'curations/:id',
          name: 'curation-detail',
          component: () => import('@/pages/CurationDetail.vue'),
          meta: { title: '专题策展' },
        },
        {
          path: 'certificates/verify/:certificateNo',
          name: 'certificate-verify',
          component: () => import('@/pages/CertificateVerify.vue'),
          meta: { title: '证书验证' },
        },
        {
          path: 'learning-path',
          component: () => import('@/pages/LearningPath.vue'),
          name: 'learning-path',
          meta: { title: '学习路径' },
        },
        {
          path: 'masters/:id',
          component: () => import('@/pages/MasterProfile.vue'),
          name: 'master-profile',
          meta: { title: '传承人主页' },
        },
        {
          path: 'master/workbench',
          component: () => import('@/pages/MasterWorkbench.vue'),
          name: 'master-workbench',
          meta: { title: '传承人工作台', requiresAuth: true, requiresMaster: true },
        },
        {
          path: 'bookings',
          component: () => import('@/pages/MasterBookings.vue'),
          name: 'bookings',
          meta: { title: '我的预约', requiresAuth: true },
        },
        {
          path: 'courses',
          component: () => import('@/pages/Courses.vue'),
          name: 'courses',
          meta: { title: '课程学习' },
        },
        {
          path: 'courses/:id',
          component: () => import('@/pages/CourseDetail.vue'),
          name: 'course-detail',
          meta: { title: '课程详情' },
        },
        {
          path: 'posts',
          component: () => import('@/pages/Posts.vue'),
          name: 'posts',
          meta: { title: '社区动态' },
        },
        {
          path: 'apply-master',
          component: () => import('@/pages/ApplyMaster.vue'),
          name: 'apply-master',
          meta: { title: '传承人申请', requiresAuth: true },
        },
        {
          path: 'search',
          component: () => import('@/pages/Search.vue'),
          name: 'search',
          meta: { title: '搜索' },
        },
        {
          path: 'questions',
          component: () => import('@/pages/Questions.vue'),
          name: 'questions',
          meta: { title: '问答社区' },
        },
        {
          path: 'questions/:id',
          component: () => import('@/pages/QuestionDetail.vue'),
          name: 'question-detail',
          meta: { title: '问题详情' },
        },
        {
          path: 'heritage-calendar',
          component: () => import('@/pages/HeritageCalendar.vue'),
          name: 'heritage-calendar',
          meta: { title: '文化日历' },
        },
        {
          path: 'messages',
          component: () => import('@/pages/Messages.vue'),
          name: 'messages',
          meta: { title: '私信', requiresAuth: true },
        },
        {
          path: 'points',
          component: () => import('@/pages/Points.vue'),
          name: 'points',
          meta: { title: '积分勋章', requiresAuth: true },
        },
        {
          path: 'checkin',
          component: () => import('@/pages/CheckIn.vue'),
          name: 'checkin',
          meta: { title: '每日签到' },
        },
        {
          path: 'leaderboard',
          component: () => import('@/pages/Leaderboard.vue'),
          name: 'leaderboard',
          meta: { title: '排行榜' },
        },
        {
          path: 'heritage-quiz',
          component: () => import('@/pages/HeritageQuiz.vue'),
          name: 'heritage-quiz',
          meta: { title: '答题闯关' },
        },
        {
          path: 'heritage-map',
          component: () => import('@/pages/HeritageMap.vue'),
          name: 'heritage-map',
          meta: { title: '非遗地图' },
        },
        {
          path: 'daily-knowledge',
          component: () => import('@/pages/DailyKnowledge.vue'),
          name: 'daily-knowledge',
          meta: { title: '每日知识' },
        },
        {
          path: 'admin',
          name: 'admin',
          component: () => import('@/pages/Admin.vue'),
          meta: { title: '运营管理后台', requiresAuth: true, requiresAdmin: true },
        },
      ],
    },
    { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/pages/NotFound.vue'), meta: { title: '页面不存在' } },
  ],
  scrollBehavior(_to, _from, savedPosition) {
    // 浏览器前进/后退时恢复原滚动位置，普通跳转回到顶部
    return savedPosition ?? { top: 0 }
  },
})

function currentRole() {
  try {
    const raw = localStorage.getItem('cy_user')
    return raw ? (JSON.parse(raw) as { role?: string }).role : undefined
  } catch {
    return undefined
  }
}

// 前端守卫只负责导航体验，所有写操作仍由服务端再次鉴权。
router.beforeEach((to) => {
  const token = localStorage.getItem('cy_token')
  if (to.meta.requiresAuth && !token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  const role = currentRole()
  if (to.meta.requiresAdmin && role !== 'ADMIN') return { name: 'home' }
  if (to.meta.requiresMaster && role !== 'MASTER' && role !== 'ADMIN') return { name: 'home' }
  return true
})

// 同步浏览器标签页标题，便于用户区分历史记录与多标签
router.afterEach((to) => {
  const title = typeof to.meta.title === 'string' ? to.meta.title : ''
  document.title = title ? `${title} · 承艺` : '承艺 · 非遗数字传承平台'
})

export default router
