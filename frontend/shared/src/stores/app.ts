import { defineStore } from 'pinia'
import { ref } from 'vue'
import { api } from '../api/http'
import type { NoticeItem, ServiceStatus } from '../api/types'

export interface CodeItem {
  groupCode: string
  code: string
  displayName: string
  sortOrder: number
}

/**
 * 앱 전역 상태: 서비스 상태(점검 모드·가입 허용·공지)와 공통코드 표시명.
 * 공통코드 값은 API 계약이고 화면 라벨은 표시명으로 한다(12_개발기준 3장).
 */
export const useAppStore = defineStore('app', () => {
  const maintenance = ref(false)
  const signupEnabled = ref(true)
  const notices = ref<NoticeItem[]>([])
  const dismissedNotices = ref<number[]>([])
  const codes = ref<Record<string, CodeItem[]>>({})
  let statusLoaded = false
  let codesLoading: Promise<void> | null = null

  async function loadStatus(force = false) {
    if (statusLoaded && !force) return
    try {
      const status = await api.get<ServiceStatus>('/public/status')
      maintenance.value = status.maintenance
      signupEnabled.value = status.signupEnabled
      notices.value = status.notices
      statusLoaded = true
    } catch {
      // 상태를 못 받아도 화면은 그대로 쓴다
    }
  }

  function enterMaintenance() {
    maintenance.value = true
  }

  function dismissNotice(id: number) {
    dismissedNotices.value = [...dismissedNotices.value, id]
  }

  function loadCodes(): Promise<void> {
    if (Object.keys(codes.value).length > 0) return Promise.resolve()
    if (!codesLoading) {
      codesLoading = api
        .get<Record<string, CodeItem[]>>('/public/codes')
        .then((data) => {
          codes.value = data
        })
        .catch(() => {
          codesLoading = null
        })
    }
    return codesLoading ?? Promise.resolve()
  }

  /** 코드 표시명. 아직 못 받았거나 없으면 코드 값을 그대로 보여준다. */
  function label(group: string, code: string | null | undefined): string {
    if (!code) return '-'
    return codes.value[group]?.find((c) => c.code === code)?.displayName ?? code
  }

  function options(group: string): CodeItem[] {
    return codes.value[group] ?? []
  }

  return {
    maintenance, signupEnabled, notices, dismissedNotices, codes,
    loadStatus, enterMaintenance, dismissNotice, loadCodes, label, options,
  }
})
