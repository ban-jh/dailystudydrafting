import type { Role } from '@shared/api/types'

/**
 * 역할별 상단 메뉴. 로그인 후에는 GET /api/user/menus(역할·권한 반영) 응답을 쓰고,
 * 응답이 없을 때(개발용 가짜 로그인 등)만 이 고정값을 쓴다(docs/메뉴구조도.md).
 */
export const NAV_BY_ROLE: Record<Exclude<Role, 'ADMIN'>, { label: string; to: string }[]> = {
  STUDENT: [
    { label: '오늘의 학습', to: '/student/home' },
    { label: '과목 선택', to: '/student/courses' },
    { label: '내 학습 결과', to: '/student/results' },
    { label: '학습 일정', to: '/student/calendar' },
  ],
  PARENT: [
    { label: '자녀 학습 결과', to: '/parent/results' },
    { label: '자녀 연결·설정', to: '/parent/settings' },
  ],
}

export const HOME_BY_ROLE: Record<Role, string> = {
  STUDENT: '/student/home',
  PARENT: '/parent/results',
  ADMIN: '/login',
}

export const PROFILE_BY_ROLE: Record<Exclude<Role, 'ADMIN'>, string> = {
  STUDENT: '/student/profile',
  PARENT: '/parent/settings',
}
