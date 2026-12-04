<script setup lang="ts">
/**
 * AD-03 AI 생성 탭: 수량·학습 범위 메모로 생성 요청, 작업 상태 확인(진행 중이면 3초마다 다시 확인), 실패 시 재시도.
 * 결과는 새 작성 중(DRAFT) 버전이 되고, 검수·승인을 거쳐야 학생에게 보인다.
 */
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import FormField from '@shared/components/FormField.vue'
import LoadState from '@shared/components/LoadState.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import TextAreaField from '@shared/components/TextAreaField.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { formatDateTime } from '@shared/utils/format'
import { adminApi } from '@/api'

const props = defineProps<{ chapterId: number; hasOpenVersion: boolean }>()
const emit = defineEmits<{ openPackage: [packageId: number] }>()

const app = useAppStore()
const form = reactive({ materialCount: '', checkCount: '', basicCount: '', advancedCount: '', scopeMemo: '' })
const requesting = ref(false)
const message = ref<{ tone: 'success' | 'error'; text: string } | null>(null)
const jobs = useLoader(() => adminApi.aiJobs({ chapterId: props.chapterId, page: 1, size: 20 }))
const active = computed(() => jobs.data.value?.items.some((j) => j.status === 'QUEUED' || j.status === 'GENERATING') ?? false)

let timer: ReturnType<typeof setInterval> | null = null
let wasActive = false
watch(active, (on) => {
  if (on && !timer) timer = setInterval(() => jobs.reload(), 3000)
  if (!on && timer) {
    clearInterval(timer)
    timer = null
    if (wasActive) message.value = { tone: 'success', text: '생성 작업이 끝났습니다. 결과를 확인하세요.' }
  }
  wasActive = on
})
onBeforeUnmount(() => timer && clearInterval(timer))

const num = (v: string) => (v ? Number(v) : 0)

async function request() {
  message.value = null
  requesting.value = true
  try {
    await adminApi.requestAi(props.chapterId, {
      materialCount: num(form.materialCount), checkCount: num(form.checkCount), basicCount: num(form.basicCount),
      advancedCount: num(form.advancedCount), scopeMemo: form.scopeMemo.trim() || null,
    })
    message.value = { tone: 'success', text: '생성을 요청했습니다. 보통 1분 안에 끝나요.' }
    await jobs.reload()
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e, '요청하지 못했습니다.') }
  } finally {
    requesting.value = false
  }
}

async function retry(jobId: number) {
  message.value = null
  try {
    await adminApi.retryAi(jobId)
    await jobs.reload()
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  }
}

const TONE: Record<string, 'primary' | 'success' | 'danger' | 'neutral'> = { QUEUED: 'neutral', GENERATING: 'primary', GENERATED: 'success', FAILED: 'danger' }
</script>

<template>
  <div class="flex flex-col gap-5">
    <section class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5">
      <div class="flex flex-col gap-1">
        <h2 class="text-lg font-bold text-ink">AI로 초안 만들기</h2>
        <p class="text-sm text-muted">과목·학년·챕터 정보와 메모만 AI에 보냅니다(학생 정보는 보내지 않아요). 비운 수량은 필수 구성 기준값을 씁니다.</p>
      </div>
      <AlertBox v-if="hasOpenVersion" tone="warning">작성·검수 중인 버전이 있으면 생성할 수 없습니다. 그 버전을 승인하거나 반려 후 처리한 뒤 요청하세요.</AlertBox>
      <div class="grid grid-cols-2 gap-3 md:grid-cols-4">
        <FormField id="ai-m" v-model="form.materialCount" label="학습자료(건)" type="number" placeholder="기본값" />
        <FormField id="ai-c" v-model="form.checkCount" label="기초 확인(문항)" type="number" placeholder="기본값" />
        <FormField id="ai-b" v-model="form.basicCount" label="기본(문항)" type="number" placeholder="기본값" />
        <FormField id="ai-a" v-model="form.advancedCount" label="심화(문항)" type="number" placeholder="기본값" />
      </div>
      <TextAreaField id="ai-memo" v-model="form.scopeMemo" label="학습 범위 메모(선택)" :rows="3" :maxlength="1000"
        placeholder="예) 등식의 성질과 일차방정식 풀이까지, 활용 문제는 제외" />
      <AlertBox v-if="message" :tone="message.tone">{{ message.text }}</AlertBox>
      <div><BaseButton :loading="requesting" :disabled="hasOpenVersion || active" @click="request">생성 요청</BaseButton></div>
    </section>

    <section class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5" aria-live="polite">
      <h2 class="text-lg font-bold text-ink">생성 작업</h2>
      <LoadState :loading="jobs.loading.value" :error="jobs.error.value" :ready="!!jobs.data.value" :rows="1" @retry="jobs.reload">
        <p v-if="!jobs.data.value?.items.length" class="text-sm text-muted">요청한 작업이 없습니다.</p>
        <ul v-else class="flex flex-col divide-y divide-line">
          <li v-for="j in jobs.data.value.items" :key="j.jobId" class="flex flex-wrap items-center gap-3 py-3">
            <StatusBadge :tone="TONE[j.status]">{{ app.label('AI_STATUS', j.status) }}</StatusBadge>
            <div class="flex min-w-0 flex-1 flex-col">
              <span class="text-sm text-ink">{{ formatDateTime(j.createdAt) }} · {{ j.requestedByName }} · {{ j.modelName ?? '모델 미정' }} · 프롬프트 {{ j.promptVersion }}</span>
              <span v-if="j.errorMessage" class="text-[13px] text-danger">{{ j.errorMessage }}</span>
            </div>
            <BaseButton v-if="j.status === 'GENERATED' && j.resultPackageId" variant="secondary" @click="emit('openPackage', j.resultPackageId)">결과 보기</BaseButton>
            <BaseButton v-if="j.status === 'FAILED'" variant="secondary" :disabled="hasOpenVersion || active" @click="retry(j.jobId)">다시 시도</BaseButton>
          </li>
        </ul>
      </LoadState>
    </section>
  </div>
</template>
