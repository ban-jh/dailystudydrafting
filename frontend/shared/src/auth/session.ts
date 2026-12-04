import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { api, setAuthHandlers } from '../api/http'
import type { MenuNode, Role, SessionUser } from '../api/types'

export type AuthScope = 'user' | 'admin'

interface LoginResult {
  accessToken: string
  expiresIn: number
  user: SessionUser
}

/**
 * 로그인 경로는 학생·학부모(/auth/login)와 관리자(/admin/auth/login)가 다르고,
 * 재발급·로그아웃은 같은 경로를 쓴다(14_API목록 1장). 각 앱은 자기 영역 역할만 받는다.
 */
const LOGIN: Record<AuthScope, string> = { user: '/auth/login', admin: '/admin/auth/login' }
const MENUS: Record<AuthScope, string> = { user: '/user/menus', admin: '/admin/menus' }

/**
 * 로그인한 적이 있다는 표시(토큰 아님). 없으면 새로고침 때 재발급을 시도하지 않는다
 * (로그인 전 화면에서 불필요한 401 요청을 줄인다).
 */
const HINT = 'ds:session'

function setHint(on: boolean) {
  try {
    if (on) localStorage.setItem(HINT, '1')
    else localStorage.removeItem(HINT)
  } catch {
    // 저장소를 못 쓰면 매번 재발급을 시도한다
  }
}

function hasHint(): boolean {
  try {
    return localStorage.getItem(HINT) !== null
  } catch {
    return true
  }
}

function roleFits(scope: AuthScope, role: Role) {
  return scope === 'admin' ? role === 'ADMIN' : role !== 'ADMIN'
}

/**
 * 세션 스토어. 액세스 토큰은 메모리에만 두고(12_개발기준 4장), 새로고침 시 restore()가 리프레시 쿠키로 다시 받는다.
 * 여러 요청이 동시에 만료되어도 재발급은 한 번만 한다(리프레시 토큰은 쓰면 바뀐다).
 */
export const useSessionStore = defineStore('session', () => {
  const scope = ref<AuthScope>('user')
  const accessToken = ref<string | null>(null)
  const user = ref<SessionUser | null>(null)
  const menus = ref<MenuNode[]>([])
  const restored = ref(false)
  let refreshing: Promise<boolean> | null = null

  const isAuthenticated = computed(() => user.value !== null)
  const role = computed<Role | null>(() => user.value?.role ?? null)

  function apply(result: LoginResult) {
    accessToken.value = result.accessToken
    user.value = result.user
    setHint(true)
  }

  function clear() {
    accessToken.value = null
    user.value = null
    menus.value = []
    setHint(false)
  }

  async function loadMenus() {
    try {
      menus.value = await api.get<MenuNode[]>(MENUS[scope.value])
    } catch {
      menus.value = []
    }
  }

  async function login(email: string, password: string) {
    apply(await api.post<LoginResult>(LOGIN[scope.value], { email, password }))
    await loadMenus()
  }

  function refresh(): Promise<boolean> {
    if (!refreshing) {
      refreshing = (async () => {
        try {
          const result = await api.post<LoginResult>('/auth/refresh')
          if (!roleFits(scope.value, result.user.role)) {
            clear()
            return false
          }
          apply(result)
          return true
        } catch {
          clear()
          return false
        } finally {
          refreshing = null
        }
      })()
    }
    return refreshing
  }

  /** 앱 시작 후 첫 라우팅에서 한 번 호출한다. */
  async function restore() {
    if (restored.value) return
    restored.value = true
    const mockRole = import.meta.env.DEV ? (import.meta.env.VITE_DEV_MOCK_ROLE as Role | undefined) : undefined
    if (mockRole) {
      // 개발 전용: 백엔드 없이 화면 배치만 볼 때 (.env.development.local 에서 설정)
      user.value = { userId: 0, name: `개발용 ${mockRole}`, role: mockRole, status: 'ACTIVE' }
      return
    }
    if (!hasHint()) return
    if (await refresh()) await loadMenus()
  }

  /** 계정 상태가 바뀌었을 수 있을 때(동의 처리 후 등) 사용자 정보를 다시 받는다. */
  async function reloadMe() {
    if (!user.value) return
    const me = await api.get<SessionUser>('/me')
    user.value = { ...user.value, ...me }
  }

  async function logout() {
    try {
      await api.post('/auth/logout')
    } finally {
      clear()
    }
  }

  /** 비밀번호를 바꾸면 다른 기기 로그인은 끊기고, 이 기기는 서버가 새 리프레시 쿠키를 준다. */
  async function changePassword(currentPassword: string, newPassword: string) {
    await api.put('/me/password', { currentPassword, newPassword })
  }

  function init(appScope: AuthScope, onUnauthorized: () => void, onMaintenance?: () => void) {
    scope.value = appScope
    setAuthHandlers({ getAccessToken: () => accessToken.value, refresh, onUnauthorized, onMaintenance })
  }

  return {
    scope, accessToken, user, role, menus, isAuthenticated,
    init, login, logout, restore, refresh, reloadMe, loadMenus, changePassword, clear,
  }
})
