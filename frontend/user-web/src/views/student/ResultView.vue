<script setup lang="ts">
/** ST-05 풀이 결과: 총점·맞힌 수, 문항별 정오·내 답·정답·해설(제출 당시 버전). 분석 그래프는 두지 않는다. */
import { useRoute } from 'vue-router'
import LoadState from '@shared/components/LoadState.vue'
import QuestionCard from '@shared/components/QuestionCard.vue'
import StateMessage from '@shared/components/StateMessage.vue'
import { useLoader } from '@shared/composables/useLoader'
import { QUESTION_SET_LABEL, formatDateTime } from '@shared/utils/format'
import { studentApi } from '@/api'

const route = useRoute()
const { data, loading, error, errorCode, reload } = useLoader(() => studentApi.attempt(Number(route.params.attemptId)))
</script>

<template>
  <div class="flex flex-col gap-6">
    <LoadState :loading="loading" :error="errorCode === 'NOT_FOUND' ? null : error" :ready="!!data" @retry="reload">
      <StateMessage v-if="errorCode === 'NOT_FOUND'" title="풀이 기록을 찾을 수 없습니다">
        <RouterLink to="/student/results" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">내 학습 결과</RouterLink>
      </StateMessage>

      <template v-else-if="data">
        <div class="flex flex-col gap-1.5">
          <p class="text-[15px] text-muted">{{ data.subjectName }} · {{ QUESTION_SET_LABEL[data.questionSet] }} 문제 · {{ formatDateTime(data.submittedAt) }}</p>
          <h1 class="text-[26px] font-bold text-ink md:text-[30px]">{{ data.chapterTitle }}</h1>
        </div>

        <section class="flex flex-wrap items-center gap-6 rounded-card border border-line bg-surface px-6 py-5" aria-label="점수">
          <p class="flex items-baseline gap-1">
            <span class="text-[44px] leading-none font-bold text-primary tabular-nums">{{ data.score }}</span>
            <span class="text-lg text-muted">점</span>
          </p>
          <p class="text-[15px] text-body tabular-nums">{{ data.totalCount }}문항 중 <strong class="text-ink">{{ data.correctCount }}문항</strong> 정답</p>
          <div class="ml-auto flex flex-wrap gap-2">
            <RouterLink :to="{ path: `/student/chapters/${data.chapterId}/quiz`, query: { type: data.questionSet, ...(data.scheduleItemId ? { item: String(data.scheduleItemId) } : {}) } }"
              class="inline-flex h-11 items-center rounded-button bg-primary px-4 text-sm font-bold text-white">같은 챕터 다시 풀기</RouterLink>
            <RouterLink to="/student/courses" class="inline-flex h-11 items-center rounded-button border border-line-strong bg-surface px-4 text-sm">다른 챕터 선택</RouterLink>
            <RouterLink to="/student/home" class="inline-flex h-11 items-center rounded-button border border-line-strong bg-surface px-4 text-sm">학습 홈</RouterLink>
          </div>
        </section>

        <ol class="flex flex-col gap-4">
          <li v-for="(q, i) in data.questions" :key="q.questionId" class="rounded-card border border-line bg-surface p-5 md:p-7">
            <QuestionCard :question="q" :number="i + 1" :total="data.questions.length" mode="review"
              :review="{ correct: q.correct, selectedChoiceId: q.selectedChoiceId, answerText: q.answerText,
                correctChoiceId: q.correctChoiceId, correctAnswerText: q.correctAnswerText, explanationMd: q.explanationMd }" />
          </li>
        </ol>
      </template>
    </LoadState>
  </div>
</template>
