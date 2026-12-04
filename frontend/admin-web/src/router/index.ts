import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { installGuard } from '@shared/router/guard'
import AdminLayout from '@/layouts/AdminLayout.vue'
import { ADMIN_HOME } from '@/navigation'

const ADMIN = ['ADMIN'] as const

/** 경로·화면 ID는 docs/11_화면컨텐츠.md 6장. AD-08~10은 2차. */
const routes: RouteRecordRaw[] = [
  { path: '/', redirect: ADMIN_HOME },
  { path: '/admin/login', component: () => import('@/views/LoginView.vue'), meta: { screenId: 'AD-00', title: '관리자 로그인', public: true } },
  {
    path: '/admin',
    component: AdminLayout,
    meta: { roles: [...ADMIN], title: '관리자' },
    children: [
      { path: '', redirect: ADMIN_HOME },
      { path: 'contents', component: () => import('@/views/content/ContentListView.vue'), meta: { screenId: 'AD-01', title: '학습 정보 목록', roles: [...ADMIN] } },
      { path: 'subjects', component: () => import('@/views/content/SubjectsView.vue'), meta: { screenId: 'AD-02', title: '과목·교과서·챕터 편집', roles: [...ADMIN] } },
      { path: 'chapters/:chapterId/content', component: () => import('@/views/content/edit/ContentEditView.vue'), meta: { screenId: 'AD-03', title: '콘텐츠 편집', roles: [...ADMIN] } },
      { path: 'schedules', component: () => import('@/views/schedule/SchedulesView.vue'), meta: { screenId: 'AD-06', title: '일일 학습 스케줄', roles: [...ADMIN] } },
      { path: 'settings', component: () => import('@/views/system/SettingsView.vue'), meta: { screenId: 'AD-07', title: '서비스 설정', roles: [...ADMIN] } },
      { path: 'holidays', component: () => import('@/views/system/HolidaysView.vue'), meta: { screenId: 'AD-11', title: '공휴일 관리', roles: [...ADMIN] } },
      { path: 'users', component: () => import('@/views/system/UsersView.vue'), meta: { screenId: 'AD-12', title: '사용자 관리', roles: [...ADMIN] } },
      { path: '403', component: () => import('@/views/ForbiddenPage.vue'), meta: { title: '접근 권한 없음' } },
    ],
  },
  { path: '/:pathMatch(.*)*', component: () => import('@/views/NotFoundPage.vue'), meta: { title: '페이지 없음', public: true } },
]

export const router = createRouter({ history: createWebHistory(), routes, scrollBehavior: (_to, _from, saved) => saved ?? { top: 0 } })

installGuard(router, { loginPath: '/admin/login', forbiddenPath: '/admin/403', appName: 'Daily Study 관리자' })
