<script setup lang="ts">
/**
 * 문항 뷰어(학생 풀이·기초 확인·결과, 관리자 미리보기 공용).
 * - mode=answer: 선택지·답 입력(정답·해설 없음)
 * - mode=review: 내 답·정답·해설 표시
 * - mode=preview: 정답 표시(관리자)
 */
import { computed } from 'vue'
import MarkdownView, { type AttachmentItem } from './MarkdownView.vue'

export interface QuestionChoice {
  choiceId: number
  label: string
  bodyMd: string
  isCorrect?: boolean
}

export interface QuestionData {
  questionId: number
  questionType: string
  bodyMd: string
  choices: QuestionChoice[]
  attachments?: AttachmentItem[]
  answerText?: string | null
  explanationMd?: string | null
}

export interface AnswerValue {
  choiceId?: number | null
  answerText?: string
}

export interface ReviewData {
  correct: boolean
  selectedChoiceId?: number | null
  answerText?: string | null
  correctChoiceId?: number | null
  correctAnswerText?: string | null
  explanationMd?: string | null
}

const props = withDefaults(defineProps<{
  question: QuestionData
  number?: number
  total?: number
  mode?: 'answer' | 'review' | 'preview'
  review?: ReviewData | null
  disabled?: boolean
}>(), { mode: 'answer', review: null })

const answer = defineModel<AnswerValue>('answer', { default: () => ({}) })

const isChoice = computed(() => props.question.questionType === 'MULTIPLE_CHOICE')
const name = computed(() => `q-${props.question.questionId}`)

function choiceState(c: QuestionChoice): 'correct' | 'wrong' | 'picked' | 'none' {
  if (props.mode === 'preview') return c.isCorrect ? 'correct' : 'none'
  if (props.mode === 'review' && props.review) {
    if (c.choiceId === props.review.correctChoiceId) return 'correct'
    if (c.choiceId === props.review.selectedChoiceId) return 'wrong'
    return 'none'
  }
  return answer.value.choiceId === c.choiceId ? 'picked' : 'none'
}

const stateClass = {
  correct: 'border-success bg-success-soft',
  wrong: 'border-danger bg-danger-soft',
  picked: 'border-primary bg-primary-soft',
  none: 'border-line bg-surface',
}

function pick(c: QuestionChoice) {
  if (props.mode !== 'answer' || props.disabled) return
  answer.value = { choiceId: c.choiceId }
}

function setText(value: string) {
  answer.value = { answerText: value }
}
</script>

<template>
  <article class="flex flex-col gap-4" :aria-labelledby="`${name}-title`">
    <header class="flex items-center gap-2">
      <span :id="`${name}-title`" class="text-sm font-bold text-primary tabular-nums">
        {{ number ? `${number}${total ? ` / ${total}` : ''}` : '문제' }}
      </span>
      <span class="text-xs text-muted">{{ isChoice ? '객관식' : '단답형' }}</span>
      <span v-if="mode === 'review' && review" class="ml-auto text-sm font-bold"
        :class="review.correct ? 'text-success' : 'text-danger'">{{ review.correct ? '정답' : '오답' }}</span>
    </header>

    <MarkdownView :source="question.bodyMd" :attachments="question.attachments" />

    <fieldset v-if="isChoice" class="flex flex-col gap-2">
      <legend class="sr-only">선택지</legend>
      <label v-for="c in question.choices" :key="c.choiceId"
        class="flex items-start gap-3 rounded-control border-2 px-4 py-3 transition-colors"
        :class="[stateClass[choiceState(c)], mode === 'answer' && !disabled ? 'cursor-pointer hover:border-primary' : '']">
        <input type="radio" :name="name" :value="c.choiceId" :checked="choiceState(c) === 'picked'"
          :disabled="mode !== 'answer' || disabled" class="mt-1.5 size-4 shrink-0 accent-primary" @change="pick(c)" />
        <span class="shrink-0 font-bold text-ink">{{ c.label }}</span>
        <MarkdownView :source="c.bodyMd" compact class="min-w-0 flex-1" />
        <span v-if="choiceState(c) === 'correct'" class="shrink-0 text-xs font-bold text-success">정답</span>
        <span v-else-if="choiceState(c) === 'wrong'" class="shrink-0 text-xs font-bold text-danger">내 답</span>
      </label>
    </fieldset>

    <div v-else class="flex flex-col gap-2">
      <label v-if="mode === 'answer'" :for="`${name}-input`" class="text-sm font-medium text-ink">답 입력</label>
      <input v-if="mode === 'answer'" :id="`${name}-input`" :value="answer.answerText ?? ''" :disabled="disabled"
        maxlength="200" autocomplete="off"
        class="h-12 rounded-control border border-line-strong bg-surface px-3.5 text-[15px] text-ink outline-none focus:border-primary"
        @input="setText(($event.target as HTMLInputElement).value)" />
      <dl v-else class="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1.5 rounded-control bg-subtle px-4 py-3 text-[15px]">
        <template v-if="mode === 'review'">
          <dt class="text-muted">내 답</dt>
          <dd :class="review?.correct ? 'text-success' : 'text-danger'">{{ review?.answerText || '(미응답)' }}</dd>
        </template>
        <dt class="text-muted">정답</dt>
        <dd class="font-bold text-ink">{{ mode === 'review' ? review?.correctAnswerText : question.answerText }}</dd>
      </dl>
    </div>

    <div v-if="mode !== 'answer' && (review?.explanationMd || question.explanationMd)"
      class="rounded-control border border-line bg-canvas px-4 py-3">
      <p class="mb-1 text-sm font-bold text-ink">해설</p>
      <MarkdownView :source="review?.explanationMd ?? question.explanationMd" compact />
    </div>
  </article>
</template>
