import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useSessionStore } from '@shared/auth/session'
import { installGuard } from '@shared/router/guard'
import UserLayout from '@/layouts/UserLayout.vue'
import { HOME_BY_ROLE } from '@/navigation'

/**
 * 경로·화면 ID는 docs/11_화면컨텐츠.md 그대로 쓴다.
 */
const routes: RouteRecordRaw[] = [
  // 역할별 첫 화면으로 보낸다(가드가 세션을 복구한 뒤 실행된다): 학생 ST-01, 학부모 PA-01
  { path: '/', component: () => import('@shared/views/PlaceholderView.vue'), beforeEnter: () => HOME_BY_ROLE[useSessionStore().role ?? 'STUDENT'], meta: { title: '홈' } },

  // 로그인 전 공통 (AU)
  { path: '/login', component: () => import('@/views/auth/LoginView.vue'), meta: { screenId: 'AU-01', title: '로그인', public: true } },
  { path: '/signup/student', component: () => import('@/views/auth/SignupStudentView.vue'), meta: { screenId: 'AU-02', title: '학생 회원가입', public: true } },
  { path: '/signup/parent', component: () => import('@/views/auth/SignupParentView.vue'), meta: { screenId: 'AU-03', title: '학부모 회원가입', public: true } },
  { path: '/find-password', component: () => import('@/views/auth/FindPasswordView.vue'), meta: { screenId: 'AU-05', title: '비밀번호 찾기', public: true } },

  // 학생 (ST)
  {
    path: '/student',
    component: UserLayout,
    meta: { roles: ['STUDENT'], title: '학생' },
    children: [
      { path: 'home', component: () => import('@/views/student/HomeView.vue'), meta: { screenId: 'ST-01', title: '오늘의 학습', roles: ['STUDENT'] } },
      { path: 'courses', component: () => import('@/views/student/CoursesView.vue'), meta: { screenId: 'ST-02', title: '과목·챕터 선택', roles: ['STUDENT'] } },
      { path: 'chapters/:chapterId', component: () => import('@/views/student/ChapterView.vue'), meta: { screenId: 'ST-03', title: '챕터 학습', roles: ['STUDENT'] } },
      { path: 'chapters/:chapterId/quiz', component: () => import('@/views/student/QuizView.vue'), meta: { screenId: 'ST-04', title: '문제 풀이', roles: ['STUDENT'] } },
      { path: 'results/:attemptId', component: () => import('@/views/student/ResultView.vue'), meta: { screenId: 'ST-05', title: '풀이 결과', roles: ['STUDENT'] } },
      { path: 'results', component: () => import('@/views/student/ResultsView.vue'), meta: { screenId: 'ST-06', title: '내 학습 결과', roles: ['STUDENT'] } },
      { path: 'profile', component: () => import('@/views/student/ProfileView.vue'), meta: { screenId: 'ST-07', title: '학생 정보', roles: ['STUDENT'] } },
      { path: 'calendar', component: () => import('@/views/student/CalendarView.vue'), meta: { screenId: 'ST-08', title: '학습 일정', roles: ['STUDENT'] } },
    ],
  },

  // 학부모 (PA)
  {
    path: '/parent',
    component: UserLayout,
    meta: { roles: ['PARENT'], title: '학부모' },
    children: [
      { path: 'results', component: () => import('@/views/parent/ParentResultsView.vue'), meta: { screenId: 'PA-01', title: '자녀 학습 결과', roles: ['PARENT'] } },
      { path: 'settings', component: () => import('@/views/parent/ParentSettingsView.vue'), meta: { screenId: 'PA-03', title: '자녀 연결·계정 설정', roles: ['PARENT'] } },
    ],
  },

  { path: '/403', component: () => import('@/views/ForbiddenPage.vue'), meta: { title: '접근 권한 없음' } },
  { path: '/:pathMatch(.*)*', component: () => import('@/views/NotFoundPage.vue'), meta: { title: '페이지 없음', public: true } },
]

export const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: (to, _from, saved) => saved ?? (to.hash ? false : { top: 0 }),
})

installGuard(router, { loginPath: '/login', forbiddenPath: '/403', appName: 'Daily Study' })
