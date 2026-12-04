<script setup lang="ts">
/**
 * ST-04 문제 풀이: 기본/심화 탭(유형별 답안 유지), 이전/다음·번호 이동, 브라우저 임시 보관,
 * 미응답 확인, 제출(중복 방지 키). 제출 전에는 정답·해설을 보여주지 않는다.
 */
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError } from '@shared/api/http'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import LoadState from '@shared/components/LoadState.vue'
import QuestionCard from '@shared/components/QuestionCard.vue'
import StateMessage from '@shared/components/StateMessage.vue'
import TabBar from '@shared/components/TabBar.vue'
import { errorMessage, useLeaveGuard } from '@shared/composables/useLoader'
import { newKey, studentApi, type QuestionSetView } from '@/api'
import {
  clearDraft, draftKey, isAnswered, loadDraft, saveDraft, toAnswerInputs, unansweredNumbers, type AnswerValue,
} from '@/utils/quizDraft'

type SetKey = 'BASIC' | 'ADVANCED'

const route = useRoute()
const router = useRouter()
const chapterId = Number(route.params.chapterId)
const item = route.query.item ? Number(route.query.item) : null
const set = ref<SetKey>(route.query.type === 'ADVANCED' ? 'ADVANCED' : 'BASIC')

interface SetState {
  view: QuestionSetView | null
  answers: Record<number, AnswerValue>
  key: string
  index: number
  loading: boolean
  error: string | null
  notFound: boolean
}

const sets = reactive<Record<SetKey, SetState>>({
  BASIC: { view: null, answers: {}, key: newKey(), index: 0, loading: false, error: null, notFound: false },
  ADVANCED: { view: null, answers: {}, key: newKey(), index: 0, loading: false, error: null, notFound: false },
})
const current = computed(() => sets[set.value])
const questions = computed(() => current.value.view?.questions ?? [])
const question = computed(() => questions.value[current.value.index])

const submitting = ref(false)
const submitError = ref('')
const versionChanged = ref(false)
const confirmOpen = ref(false)
const submitted = ref(false)

const storageKey = (s: SetKey) => (sets[s].view ? draftKey(chapterId, s, sets[s].view!.packageId) : '')

async function loadSet(s: SetKey, force = false) {
  const st = sets[s]
  if (st.view && !force) return
  st.loading = true
  st.error = null
  try {
    st.view = await studentApi.questions(chapterId, s)
    const draft = loadDraft(localStorage, storageKey(s))
    st.answers = draft?.answers ?? {}
    st.key = draft?.idempotencyKey ?? newKey()
    st.index = 0
  } catch (e) {
    st.notFound = e instanceof ApiError && e.code === 'NOT_FOUND'
    st.error = errorMessage(e, '문제를 불러오지 못했습니다.')
  } finally {
    st.loading = false
  }
}

watch(set, (s) => {
  router.replace({ query: { ...route.query, type: s } })
  submitError.value = ''
  loadSet(s)
}, { immediate: true })

/** 답할 때마다 임시 보관한다(유형을 바꾸거나 화면을 떠나도 유지). */
function setAnswer(questionId: number, value: AnswerValue) {
  const st = current.value
  st.answers = { ...st.answers, [questionId]: value }
  saveDraft(localStorage, storageKey(set.value), { answers: st.answers, idempotencyKey: st.key, updatedAt: Date.now() })
}

const unanswered = computed(() => unansweredNumbers(questions.value.map((q) => q.questionId), current.value.answers))
const dirty = computed(() => !submitted.value && (['BASIC', 'ADVANCED'] as const).some((s) => Object.values(sets[s].answers).some(isAnswered)))
useLeaveGuard(dirty, '풀던 답안은 이 기기에 임시로 보관됩니다. 화면을 떠날까요?')

function go(i: number) {
  current.value.index = Math.min(Math.max(i, 0), questions.value.length - 1)
}

function requestSubmit() {
  if (unanswered.value.length) confirmOpen.value = true
  else submit()
}

async function submit() {
  const st = current.value
  if (!st.view) return
  submitError.value = ''
  submitting.value = true
  try {
    const result = await studentApi.submit(chapterId, {
      set: set.value, packageId: st.view.packageId, answers: toAnswerInputs(st.answers), scheduleItemId: item,
    }, st.key)
    clearDraft(localStorage, storageKey(set.value))
    submitted.value = true
    confirmOpen.value = false
    router.push(`/student/results/${result.attemptId}`)
  } catch (e) {
    confirmOpen.value = false
    if (e instanceof ApiError && e.code === 'INVALID_STATE') {
      versionChanged.value = true
    }
    submitError.value = errorMessage(e, '제출하지 못했습니다. 답안은 그대로 있으니 다시 제출해 주세요.')
  } finally {
    submitting.value = false
  }
}

async function reloadChanged() {
  clearDraft(localStorage, storageKey(set.value))
  versionChanged.value = false
  submitError.value = ''
  await loadSet(set.value, true)
}
</script>

<template>
  <div class="flex flex-col gap-5">
    <div class="flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-col gap-1">
        <RouterLink :to="{ path: `/student/chapters/${chapterId}`, query: item ? { item: String(item) } : {} }" class="text-sm text-primary">← 챕터 학습으로</RouterLink>
        <h1 class="text-[26px] font-bold text-ink">문제 풀이</h1>
      </div>
    </div>

    <TabBar v-model="set" label="문제 유형" :tabs="[
      { key: 'BASIC', label: '기본 문제', badge: sets.BASIC.view?.questions.length ?? '' },
      { key: 'ADVANCED', label: '심화 문제', badge: sets.ADVANCED.view?.questions.length ?? '' },
    ]" />

    <StateMessage v-if="current.notFound" title="열 수 없는 챕터입니다" description="아직 공개되지 않았거나 수강 과목이 아닌 챕터예요.">
      <RouterLink to="/student/home" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">학습 홈</RouterLink>
    </StateMessage>

    <LoadState v-else :loading="current.loading" :error="current.error" :ready="!!current.view" @retry="loadSet(set, true)">
      <StateMessage v-if="current.view && !questions.length" title="문항이 없습니다" />
      <div v-else-if="current.view && question" class="flex flex-col gap-5 md:flex-row md:items-start">

        <section class="flex min-w-0 flex-1 flex-col gap-5 rounded-card border border-line bg-surface p-5 md:p-7">
          <QuestionCard :key="question.questionId" :question="question" :number="current.index + 1" :total="questions.length"
            :answer="current.answers[question.questionId] ?? {}" @update:answer="setAnswer(question.questionId, $event)" />
          <div class="flex justify-between gap-2 border-t border-line pt-4">
            <BaseButton variant="secondary" :disabled="current.index === 0" @click="go(current.index - 1)">이전</BaseButton>
            <BaseButton v-if="current.index < questions.length - 1" @click="go(current.index + 1)">다음</BaseButton>
            <BaseButton v-else :loading="submitting" @click="requestSubmit">답안 제출</BaseButton>
          </div>
        </section>
        <aside class="flex flex-col gap-3 rounded-card border border-line bg-surface p-4 md:sticky md:top-4 md:w-60" aria-label="문항 이동">
          <p class="text-sm text-muted tabular-nums">
            {{ Object.values(current.answers).filter(isAnswered).length }} / {{ questions.length }} 답함
          </p>
          <div class="grid grid-cols-5 gap-1.5">
            <button v-for="(q, i) in questions" :key="q.questionId" type="button" @click="go(i)"
              :aria-label="`${i + 1}번 문항${isAnswered(current.answers[q.questionId]) ? ' (답함)' : ''}`"
              :aria-current="i === current.index ? 'step' : undefined"
              class="flex h-9 items-center justify-center rounded-control text-sm tabular-nums"
              :class="i === current.index ? 'bg-primary font-bold text-white' : isAnswered(current.answers[q.questionId]) ? 'bg-primary-soft text-primary-ink' : 'bg-subtle text-muted'">
              {{ i + 1 }}
            </button>
          </div>
          <BaseButton block :loading="submitting" @click="requestSubmit">답안 제출</BaseButton>
        </aside>
      </div>
    </LoadState>

    <AlertBox v-if="submitError" tone="error">
      {{ submitError }}
      <template v-if="versionChanged" #actions>
        <BaseButton variant="secondary" @click="reloadChanged">문제 다시 불러오기</BaseButton>
      </template>
    </AlertBox>

    <ConfirmDialog v-model:open="confirmOpen" title="답하지 않은 문항이 있어요" confirm-label="그대로 제출" cancel-label="계속 풀기"
      :loading="submitting" @confirm="submit">
      {{ unanswered.join(', ') }}번 문항에 답하지 않았습니다. 답하지 않은 문항은 오답으로 처리됩니다.
    </ConfirmDialog>
  </div>
</template>
