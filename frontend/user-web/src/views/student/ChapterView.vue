<script setup lang="ts">
/**
 * ST-03 챕터 학습: 학습자료(본문·그림·수식·출처) → 기초 확인 문제 즉시 채점 → 문제 풀기.
 * 정오와 관계없이 문제 풀기로 넘어갈 수 있다. 학습 홈에서 들어오면 스케줄 항목(item)을 풀이까지 전달한다.
 */
import { computed, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import LoadState from '@shared/components/LoadState.vue'
import MarkdownView from '@shared/components/MarkdownView.vue'
import QuestionCard, { type AnswerValue, type ReviewData } from '@shared/components/QuestionCard.vue'
import StateMessage from '@shared/components/StateMessage.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { studentApi } from '@/api'
import { toAnswerInputs } from '@/utils/quizDraft'

const route = useRoute()
const chapterId = Number(route.params.chapterId)
const item = route.query.item ? Number(route.query.item) : null

const { data, loading, error, errorCode, reload } = useLoader(() => studentApi.chapter(chapterId, item))

const answers = reactive<Record<number, AnswerValue>>({})
const reviews = ref<Record<number, ReviewData> | null>(null)
const checking = ref(false)
const checkError = ref('')

const checkDone = computed(() => reviews.value !== null || (data.value?.checkQuestions.length ?? 0) === 0)
const correctCount = computed(() => Object.values(reviews.value ?? {}).filter((r) => r.correct).length)

async function check() {
  checkError.value = ''
  const inputs = toAnswerInputs(answers)
  if (inputs.length === 0) {
    checkError.value = '답을 골라 주세요.'
    return
  }
  checking.value = true
  try {
    const results = await studentApi.checkAnswers(chapterId, inputs)
    const map: Record<number, ReviewData> = {}
    for (const r of results) {
      map[r.questionId] = {
        correct: r.correct,
        selectedChoiceId: answers[r.questionId]?.choiceId ?? null,
        answerText: answers[r.questionId]?.answerText ?? null,
        correctChoiceId: r.correctChoiceId,
        correctAnswerText: r.correctAnswerText,
        explanationMd: r.explanationMd,
      }
    }
    reviews.value = map
  } catch (e) {
    checkError.value = errorMessage(e, '채점하지 못했습니다.')
  } finally {
    checking.value = false
  }
}

function quizLink(type: 'BASIC' | 'ADVANCED') {
  return { path: `/student/chapters/${chapterId}/quiz`, query: { type, ...(item ? { item: String(item) } : {}) } }
}
</script>

<template>
  <div class="flex flex-col gap-6">
    <LoadState :loading="loading" :error="errorCode === 'NOT_FOUND' ? null : error" :ready="!!data" :rows="4" @retry="reload">
      <StateMessage v-if="errorCode === 'NOT_FOUND'" title="열 수 없는 챕터입니다" description="아직 공개되지 않았거나 수강 과목이 아닌 챕터예요.">
        <RouterLink to="/student/home" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">학습 홈</RouterLink>
      </StateMessage>

      <template v-else-if="data">
        <div class="flex flex-col gap-1.5">
          <p class="text-[15px] text-muted">{{ data.subjectName }} · {{ data.textbookName ?? '공통' }}</p>
          <h1 class="text-[26px] font-bold text-ink md:text-[30px]">{{ data.chapterTitle }}</h1>
        </div>

        <section class="flex flex-col gap-4" aria-labelledby="materials-title">
          <h2 id="materials-title" class="text-lg font-bold text-ink">핵심 내용</h2>
          <article v-for="m in data.materials" :key="m.materialId" class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5 md:p-7">
            <h3 class="text-[19px] font-bold text-ink">{{ m.title }}</h3>
            <MarkdownView :source="m.bodyMd" :attachments="m.attachments" />
            <p class="border-t border-line pt-3 text-[13px] text-muted">출처: {{ m.source }}</p>
          </article>
        </section>

        <section v-if="data.checkQuestions.length" class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5 md:p-7" aria-labelledby="check-title">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <h2 id="check-title" class="text-lg font-bold text-ink">기초 확인 문제</h2>
            <p v-if="reviews" class="text-sm text-muted tabular-nums">{{ data.checkQuestions.length }}문항 중 {{ correctCount }}개 정답 · 점수에는 반영되지 않아요</p>
          </div>
          <QuestionCard v-for="(q, i) in data.checkQuestions" :key="q.questionId" v-model:answer="answers[q.questionId]"
            :question="q" :number="i + 1" :total="data.checkQuestions.length"
            :mode="reviews ? 'review' : 'answer'" :review="reviews?.[q.questionId] ?? null" />
          <AlertBox v-if="checkError" tone="error">{{ checkError }}</AlertBox>
          <div v-if="!reviews"><BaseButton :loading="checking" @click="check">정답 확인</BaseButton></div>
        </section>

        <section class="flex flex-col gap-3 rounded-card border border-line bg-primary-soft p-5 md:p-7">
          <h2 class="text-lg font-bold text-ink">문제 풀기</h2>
          <p class="text-[15px] text-body">
            {{ checkDone ? '이제 문제를 풀어 볼까요? 기본 문제를 제출하면 오늘 학습이 완료돼요.' : '기초 확인 문제의 정답을 확인하면 문제 풀기로 넘어갈 수 있어요.' }}
          </p>
          <div class="flex flex-wrap gap-2.5">
            <RouterLink v-if="checkDone" :to="quizLink('BASIC')" class="inline-flex h-12 items-center rounded-button bg-primary px-6 font-bold text-white">기본 문제 풀기</RouterLink>
            <RouterLink v-if="checkDone" :to="quizLink('ADVANCED')" class="inline-flex h-12 items-center rounded-button border border-line-strong bg-surface px-6 font-bold text-ink">심화 문제 풀기</RouterLink>
            <BaseButton v-if="!checkDone" size="lg" disabled>문제 풀기</BaseButton>
          </div>
        </section>
      </template>
    </LoadState>
  </div>
</template>
