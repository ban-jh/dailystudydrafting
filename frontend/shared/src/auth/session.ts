import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { api, setAuthHandlers } from '../api/http'
import type { Role, SessionUser } from '../api/types'

export type AuthScope = 'user' | 'admin'

interface LoginResult {
  accessToken: string
  user: SessionUser
}

/** 로그인·재발급·로그아웃 경로. 학생·학부모와 관리자는 경로가 다르다 (14_API목록). */
const ENDPOINTS: Record<AuthScope, { login: string; refresh: string; logout: string }> = {
  user: { login: '/auth/login', refresh: '/auth/refresh', logout: '/auth/logout' },
  admin: { login: '/admin/auth/login', refresh: '/admin/auth/refresh', logout: '/admin/auth/logout' },
}

/**
 * 세션 스토어. 액세스 토큰은 메모리에만 두고(12_개발기준 4장),
 * 새로고침 시 restore()가 리프레시 쿠키로 다시 받는다.
 */
export const useSessionStore = defineStore('session', () => {
  const scope = ref<AuthScope>('user')
  const accessToken = ref<string | null>(null)
  const user = ref<SessionUser | null>(null)
  const restored = ref(false)

  const isAuthenticated = computed(() => user.value !== null)
  const role = computed<Role | null>(() => user.value?.role ?? null)

  function apply(result: LoginResult) {
    accessToken.value = result.accessToken
    user.value = result.user
  }

  function clear() {
    accessToken.value = null
    user.value = null
  }

  async function login(email: string, password: string) {
    apply(await api.post<LoginResult>(ENDPOINTS[scope.value].login, { email, password }))
  }

  async function refresh(): Promise<boolean> {
    try {
      apply(await api.post<LoginResult>(ENDPOINTS[scope.value].refresh))
      return true
    } catch {
      clear()
      return false
    }
  }

  /** 앱 시작 후 첫 라우팅에서 한 번 호출한다. */
  async function restore() {
    if (restored.value) return
    restored.value = true
    const mockRole = import.meta.env.DEV ? (import.meta.env.VITE_DEV_MOCK_ROLE as Role | undefined) : undefined
    if (mockRole) {
      // 개발 전용: 인증 API 구현 전 화면 확인용 (.env.development.local 에서 설정)
      user.value = { userId: 0, name: `개발용 ${mockRole}`, role: mockRole, status: 'ACTIVE' }
      return
    }
    await refresh()
  }

  async function logout() {
    try {
      await api.post(ENDPOINTS[scope.value].logout)
    } finally {
      clear()
    }
  }

  function init(appScope: AuthScope, onUnauthorized: () => void) {
    scope.value = appScope
    setAuthHandlers({ getAccessToken: () => accessToken.value, refresh, onUnauthorized })
  }

  return { scope, accessToken, user, role, isAuthenticated, init, login, logout, restore, clear }
})
