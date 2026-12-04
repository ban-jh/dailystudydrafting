/**
 * 관리자 사이드 메뉴. 개발 2단계에서 GET /api/admin/menus 응답(메뉴 권한 반영)으로 바꾼다.
 * 그 전까지는 docs/메뉴구조도.md 기준의 고정값을 쓴다.
 */
export const ADMIN_NAV: { group: string; items: { label: string; to: string }[] }[] = [
  {
    group: '콘텐츠',
    items: [
      { label: '학습 정보 목록', to: '/admin/contents' },
      { label: '과목·교과서·챕터', to: '/admin/subjects' },
      { label: '일일 학습 스케줄', to: '/admin/schedules' },
    ],
  },
  {
    group: '운영',
    items: [
      { label: '공휴일 관리', to: '/admin/holidays' },
      { label: '사용자 관리', to: '/admin/users' },
      { label: '서비스 설정', to: '/admin/settings' },
    ],
  },
]

/** 관리자 첫 화면 (11_화면컨텐츠: 로그인 후 AD-01) */
export const ADMIN_HOME = '/admin/contents'
