import type { Router } from 'vue-router'
import { useSessionStore } from '../auth/session'
import { decideAccess, type ScreenMeta } from './access'

declare module 'vue-router' {
  // eslint-disable-next-line @typescript-eslint/no-empty-object-type
  interface RouteMeta extends Partial<ScreenMeta> {}
}

/**
 * 공통 라우터 가드: 미인증 → 로그인(원래 경로 보존), 권한 없음 → 403 화면 (12_개발기준 7장).
 * 문서 제목도 meta.title 로 맞춘다.
 */
export function installGuard(router: Router, opts: { loginPath: string; forbiddenPath: string; appName: string }) {
  router.beforeEach(async (to) => {
    const session = useSessionStore()
    await session.restore()
    const decision = decideAccess(to.meta, session.role)
    if (decision === 'login') return { path: opts.loginPath, query: { redirect: to.fullPath } }
    if (decision === 'forbidden') return { path: opts.forbiddenPath }
    return true
  })

  router.afterEach((to) => {
    document.title = to.meta.title ? `${to.meta.title} · ${opts.appName}` : opts.appName
  })
}
