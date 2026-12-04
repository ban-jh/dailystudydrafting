/** 공통 응답 래퍼 (docs/12_개발기준.md 3장) */
export interface ApiFieldError {
  field: string
  message: string
}

export interface ApiSuccess<T> {
  success: true
  data: T
  message?: string
}

export interface ApiFailure {
  success: false
  data?: null
  error: ApiErrorCode
  message: string
  fieldErrors?: ApiFieldError[]
}

export type ApiResponse<T> = ApiSuccess<T> | ApiFailure

export interface PageData<T> {
  items: T[]
  totalCount: number
  page: number
  pageSize: number
  totalPages: number
}

export type ApiErrorCode =
  | 'VALIDATION_FAILED'
  | 'UNAUTHORIZED'
  | 'TOKEN_EXPIRED'
  | 'FORBIDDEN'
  | 'ACCOUNT_SUSPENDED'
  | 'CONSENT_REQUIRED'
  | 'NOT_FOUND'
  | 'DUPLICATED'
  | 'INVALID_STATE'
  | 'LOGIN_LOCKED'
  | 'MAINTENANCE'
  | 'INTERNAL_ERROR'
  | 'NETWORK_ERROR'

export type Role = 'STUDENT' | 'PARENT' | 'ADMIN'

export interface SessionUser {
  userId: number
  name: string
  role: Role
  status: 'ACTIVE' | 'CONSENT_PENDING' | 'SUSPENDED'
}
