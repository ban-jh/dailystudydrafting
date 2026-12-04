<script setup lang="ts">
/**
 * 월간 달력 (AD-06 일일 학습 스케줄, AD-11 공휴일 관리, ST-08 학습 일정).
 * - month: 'YYYY-MM' (v-model:month), selected: 'YYYY-MM-DD' (v-model:selected)
 * - marks: 날짜별 표시. 공휴일은 날짜 숫자를 빨갛게, 그 밖은 작은 표시줄로 보여준다.
 * - 칸 안 내용을 더 넣으려면 #day 슬롯을 쓴다.
 */
import { computed } from 'vue'
import { WEEKDAY_LABELS, buildMonthGrid, parseMonth, shiftMonth, toIsoDate, type CalendarDay } from '../utils/calendar'

export interface CalendarMark {
  label: string
  tone: 'holiday' | 'schedule' | 'event' | 'exam'
}

const month = defineModel<string>('month', { required: true })
const selected = defineModel<string | null>('selected', { default: null })

const props = withDefaults(
  defineProps<{
    marks?: Record<string, CalendarMark[]>
    /** 오늘 날짜. 서버 기준 날짜를 넘기면 그 값을 쓴다 */
    today?: string
  }>(),
  { marks: () => ({}) },
)

const weeks = computed(() => buildMonthGrid(month.value))
const title = computed(() => {
  const { year, month: m } = parseMonth(month.value)
  return `${year}년 ${m}월`
})
const todayIso = computed(() => props.today ?? toIsoDate(new Date()))

const toneClass: Record<CalendarMark['tone'], string> = {
  holiday: 'bg-danger-soft text-danger',
  schedule: 'bg-primary-soft text-primary-ink',
  event: 'bg-success-soft text-success',
  exam: 'bg-warning-soft text-warning',
}

function isHoliday(day: CalendarDay) {
  return day.weekday === 0 || (props.marks[day.date] ?? []).some((m) => m.tone === 'holiday')
}

function select(day: CalendarDay) {
  selected.value = day.date
  if (!day.inMonth) month.value = day.date.slice(0, 7)
}
</script>

<template>
  <section class="flex flex-col gap-3" :aria-label="title">
    <header class="flex items-center justify-between gap-3">
      <button type="button" class="flex size-9 items-center justify-center rounded-control text-body hover:bg-subtle"
        aria-label="이전 달" @click="month = shiftMonth(month, -1)">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
          <path d="M15 18l-6-6 6-6" />
        </svg>
      </button>
      <h3 class="text-lg font-bold text-ink tabular-nums" aria-live="polite">{{ title }}</h3>
      <button type="button" class="flex size-9 items-center justify-center rounded-control text-body hover:bg-subtle"
        aria-label="다음 달" @click="month = shiftMonth(month, 1)">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
          <path d="M9 18l6-6-6-6" />
        </svg>
      </button>
    </header>

    <div class="overflow-x-auto">
      <table class="w-full min-w-[320px] table-fixed border-collapse">
        <thead>
          <tr>
            <th v-for="(label, i) in WEEKDAY_LABELS" :key="label" scope="col" class="pb-2 text-xs font-medium"
              :class="i === 0 ? 'text-danger' : i === 6 ? 'text-primary' : 'text-muted'">
              {{ label }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(week, wi) in weeks" :key="wi">
            <td v-for="day in week" :key="day.date" class="h-20 border border-line p-0 align-top sm:h-24">
              <button type="button"
                class="flex size-full flex-col gap-1 p-1.5 text-left transition-colors hover:bg-subtle sm:p-2"
                :class="[day.inMonth ? 'bg-surface' : 'bg-subtle/60', selected === day.date ? 'ring-2 ring-primary ring-inset' : '']"
                :aria-pressed="selected === day.date"
                :aria-label="`${day.date}${(marks[day.date] ?? []).map((m) => ' ' + m.label).join('')}`"
                @click="select(day)">
                <span class="flex size-6 items-center justify-center rounded-full text-[13px] tabular-nums"
                  :class="[
                    day.date === todayIso ? 'bg-primary font-bold text-white' : '',
                    day.date !== todayIso && isHoliday(day) ? 'text-danger' : '',
                    day.date !== todayIso && !isHoliday(day) && day.weekday === 6 ? 'text-primary' : '',
                    day.date !== todayIso && !isHoliday(day) && day.weekday !== 6 ? 'text-ink' : '',
                    day.inMonth ? '' : 'opacity-45',
                  ]">
                  {{ day.day }}
                </span>
                <span v-for="(mark, mi) in (marks[day.date] ?? []).slice(0, 2)" :key="mi"
                  class="truncate rounded px-1 text-[11px] leading-[18px]" :class="toneClass[mark.tone]">
                  {{ mark.label }}
                </span>
                <span v-if="(marks[day.date] ?? []).length > 2" class="text-[11px] text-muted">
                  +{{ (marks[day.date] ?? []).length - 2 }}
                </span>
                <slot name="day" :day="day" />
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>
