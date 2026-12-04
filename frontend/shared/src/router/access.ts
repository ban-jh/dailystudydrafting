import type { Role } from '../api/types'

/** 라우트 meta. 화면 ID는 docs/11_화면컨텐츠.md 를 따른다. */
export interface ScreenMeta {
  screenId?: string
  title: string
  /** 로그인 없이 접근 가능 */
  public?: boolean
  /** 허용 역할. 비어 있으면 로그인한 모든 역할 */
  roles?: Role[]
}

export type AccessDecision = 'allow' | 'login' | 'forbidden'

/** 라우터 가드 판단(순수 함수라 단위 테스트한다). 서버도 같은 규칙을 다시 검사한다. */
export function decideAccess(meta: Partial<ScreenMeta>, role: Role | null): AccessDecision {
  if (meta.public) return 'allow'
  if (!role) return 'login'
  if (meta.roles && meta.roles.length > 0 && !meta.roles.includes(role)) return 'forbidden'
  return 'allow'
}
