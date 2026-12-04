import { onBeforeUnmount, onMounted, ref, shallowRef, type Ref } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ApiError } from '../api/http'

/**
 * 화면 데이터 불러오기: 로딩·오류·다시 시도(11_화면컨텐츠 공통 상태 처리).
 * immediate=false 면 load() 를 직접 부른다.
 */
export function useLoader<T>(fn: () => Promise<T>, opts: { immediate?: boolean } = {}) {
  const data = shallowRef<T | null>(null)
  const loading = ref(false)
  const error = ref<string | null>(null)
  const errorCode = ref<string | null>(null)

  async function load() {
    loading.value = true
    error.value = null
    errorCode.value = null
    try {
      data.value = await fn()
    } catch (e) {
      error.value = e instanceof ApiError ? e.message : '불러오지 못했습니다.'
      errorCode.value = e instanceof ApiError ? e.code : null
    } finally {
      loading.value = false
    }
  }

  if (opts.immediate !== false) onMounted(load)
  return { data, loading, error, errorCode, load, reload: load }
}

/** API 오류를 화면 문구로 바꾼다. 필드 오류가 있으면 필드별로 돌려준다. */
export function errorMessage(e: unknown, fallback = '처리하지 못했습니다.'): string {
  return e instanceof ApiError ? e.message : fallback
}

export function fieldErrors(e: unknown): Record<string, string> {
  const result: Record<string, string> = {}
  if (e instanceof ApiError) {
    for (const f of e.fieldErrors) result[f.field] = f.message
  }
  return result
}

/** 저장하지 않은 변경이 있으면 화면 이탈·새로고침 전에 확인한다. */
export function useLeaveGuard(dirty: Ref<boolean>, message = '저장하지 않은 내용이 있습니다. 이 화면을 떠날까요?') {
  const onBeforeUnload = (e: BeforeUnloadEvent) => {
    if (dirty.value) {
      e.preventDefault()
    }
  }
  onMounted(() => window.addEventListener('beforeunload', onBeforeUnload))
  onBeforeUnmount(() => window.removeEventListener('beforeunload', onBeforeUnload))
  onBeforeRouteLeave(() => (dirty.value ? window.confirm(message) : true))
}

/** 첫 오류 입력칸으로 포커스를 옮긴다(입력 오류 처리). */
export function focusFirstError(errors: Record<string, string>, idPrefix: string) {
  const first = Object.keys(errors).find((k) => errors[k])
  if (first) document.getElementById(`${idPrefix}-${first}`)?.focus()
}
