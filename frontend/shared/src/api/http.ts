import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import type { ApiErrorCode, ApiFailure, ApiFieldError, ApiResponse } from './types'

/**
 * 공통 API 클라이언트. 두 앱 모두 같은 도메인의 /api 로 호출한다
 * (개발: Vite 프록시, 운영: Nginx 프록시).
 */
export const http = axios.create({
  baseURL: '/api',
  withCredentials: true, // 리프레시 토큰 HttpOnly 쿠키
  timeout: 15_000,
})

/** API 오류를 화면에서 다루기 쉬운 형태로 바꾼다. */
export class ApiError extends Error {
  constructor(
    readonly code: ApiErrorCode,
    message: string,
    readonly status: number,
    readonly fieldErrors: ApiFieldError[] = [],
  ) {
    super(message)
  }
}

interface AuthHandlers {
  getAccessToken: () => string | null
  /** 리프레시 쿠키로 액세스 토큰을 다시 받는다. 성공하면 true */
  refresh: () => Promise<boolean>
  onUnauthorized: () => void
  /** 503 MAINTENANCE: 점검 화면을 보여준다 */
  onMaintenance?: () => void
}

let handlers: AuthHandlers | null = null

/** 세션 스토어가 앱 시작 시 등록한다(순환 참조를 피하려고 주입 방식 사용). */
export function setAuthHandlers(h: AuthHandlers) {
  handlers = h
}

http.interceptors.request.use((config) => {
  const token = handlers?.getAccessToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

http.interceptors.response.use(
  (res) => res,
  async (error: AxiosError<ApiFailure>) => {
    const original = error.config as (AxiosRequestConfig & { _retried?: boolean }) | undefined
    const body = error.response?.data
    if (error.response?.status === 401 && body?.error === 'TOKEN_EXPIRED' && original && !original._retried && handlers) {
      original._retried = true
      if (await handlers.refresh()) return http(original)
    }
    // 로그인·재발급 요청 자체의 401 은 화면이 처리한다(로그인 실패 안내, 세션 복구 실패)
    const isAuthCall = /^\/(admin\/)?auth\//.test(original?.url ?? '')
    if (error.response?.status === 401 && !isAuthCall) handlers?.onUnauthorized()
    if (error.response?.status === 503 && body?.error === 'MAINTENANCE') handlers?.onMaintenance?.()
    return Promise.reject(toApiError(error))
  },
)

function toApiError(error: AxiosError<ApiFailure>): ApiError {
  const body = error.response?.data
  if (body && body.success === false) {
    return new ApiError(body.error, body.message, error.response!.status, body.fieldErrors ?? [])
  }
  if (!error.response) return new ApiError('NETWORK_ERROR', '서버에 연결할 수 없습니다.', 0)
  return new ApiError('INTERNAL_ERROR', '일시적인 오류가 발생했습니다.', error.response.status)
}

/** 공통 래퍼를 벗겨 data 만 돌려준다. */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const res = await http.request<ApiResponse<T>>(config)
  const body = res.data
  if (!body.success) throw new ApiError(body.error, body.message, res.status, body.fieldErrors ?? [])
  return body.data
}

export const api = {
  get: <T>(url: string, params?: object) => request<T>({ method: 'GET', url, params }),
  post: <T>(url: string, data?: unknown, config?: AxiosRequestConfig) => request<T>({ method: 'POST', url, data, ...config }),
  put: <T>(url: string, data?: unknown) => request<T>({ method: 'PUT', url, data }),
  patch: <T>(url: string, data?: unknown) => request<T>({ method: 'PATCH', url, data }),
  delete: <T>(url: string) => request<T>({ method: 'DELETE', url }),
}
