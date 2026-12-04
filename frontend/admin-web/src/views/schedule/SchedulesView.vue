<script setup lang="ts">
/**
 * AD-06 일일 학습 스케줄: 학년별 월간 달력(편성 상태·공휴일), 날짜 편성(스케줄 가능 콘텐츠만 검색·추가,
 * 순서·공개 시간), 임시 저장·게시·게시 취소, 교과서 조합별 학생 화면 미리보기.
 */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import FormField from '@shared/components/FormField.vue'
import MonthCalendar, { type CalendarMark } from '@shared/components/MonthCalendar.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import SelectField from '@shared/components/SelectField.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import { errorMessage, useLeaveGuard } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { toIsoDate } from '@shared/utils/calendar'
import { formatDateLong, formatDateTime } from '@shared/utils/format'
import { GRADES, adminApi, type DayItem, type DayView, type MonthView, type Schedulable, type SchedulePreview, type Subject } from '@/api'

const app = useAppStore()
const grade = ref('MIDDLE_2')
const month = ref(toIsoDate(new Date()).slice(0, 7))
const date = ref<string | null>(toIsoDate(new Date()))
const monthView = ref<MonthView | null>(null)
const day = ref<DayView | null>(null)
const items = ref<DayItem[]>([])
const publishTime = ref('00:00')
const dirty = ref(false)
const busy = ref(false)
const message = ref<{ tone: 'success' | 'error'; text: string } | null>(null)
const confirmCancel = ref(false)
useLeaveGuard(dirty)

const STATUS_TONE: Record<string, 'neutral' | 'success' | 'danger'> = { DRAFT: 'neutral', PUBLISHED: 'success', CANCELED: 'danger' }

async function loadMonth() {
  try {
    monthView.value = await adminApi.month(month.value, grade.value)
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  }
}

async function loadDay() {
  if (!date.value) return
  if (dirty.value && !window.confirm('저장하지 않은 편성이 있습니다. 버리고 이동할까요?')) return
  try {
    day.value = await adminApi.day(date.value, grade.value)
    items.value = [...day.value.items]
    publishTime.value = day.value.publishTime.slice(0, 5)
    dirty.value = false
    preview.value = null
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  }
}

watch([grade, month], loadMonth)
watch([grade, date], () => {
  message.value = null
  loadDay()
})
onMounted(() => {
  loadMonth()
  loadDay()
  loadSubjects()
})

const marks = computed<Record<string, CalendarMark[]>>(() => {
  const m: Record<string, CalendarMark[]> = {}
  for (const h of monthView.value?.holidays ?? []) {
    if (h.applyYn === 'Y') (m[h.holidayDate] ??= []).push({ label: h.name, tone: 'holiday' })
  }
  for (const d of monthView.value?.days ?? []) {
    const label = `${app.label('SCHEDULE_STATUS', d.status)} ${d.itemCount}개`
    ;(m[d.studyDate] ??= []).push({ label, tone: d.status === 'PUBLISHED' ? 'event' : d.status === 'CANCELED' ? 'exam' : 'schedule' })
  }
  return m
})

// ---------------------------------------------------------------- 편성 항목
function move(i: number, delta: number) {
  const j = i + delta
  if (j < 0 || j >= items.value.length) return
  const copy = [...items.value]
  ;[copy[i], copy[j]] = [copy[j], copy[i]]
  items.value = copy
  dirty.value = true
}

function removeItem(i: number) {
  items.value = items.value.filter((_, j) => j !== i)
  dirty.value = true
}

function add(c: Schedulable) {
  if (items.value.some((i) => i.chapterId === c.chapterId)) return
  items.value = [...items.value, {
    scheduleItemId: null, chapterId: c.chapterId, chapterTitle: c.chapterTitle, subjectId: c.subjectId, subjectName: c.subjectName,
    textbookId: c.textbookId, textbookName: c.textbookName, packageId: c.packageId, version: c.version, sortOrder: items.value.length + 1, schedulable: true,
  }]
  dirty.value = true
}

async function save(): Promise<DayView | null> {
  if (!date.value) return null
  busy.value = true
  message.value = null
  try {
    const saved = await adminApi.saveDay(date.value, { grade: grade.value, publishTime: publishTime.value, chapterIds: items.value.map((i) => i.chapterId) })
    day.value = saved
    items.value = [...saved.items]
    dirty.value = false
    message.value = { tone: 'success', text: saved.status === 'PUBLISHED' ? '게시된 편성을 수정했습니다. 학생 화면에 바로 반영됩니다.' : '임시 저장했습니다.' }
    await loadMonth()
    return saved
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e, '저장하지 못했습니다.') }
    return null
  } finally {
    busy.value = false
  }
}

async function publish() {
  const saved = dirty.value || !day.value?.scheduleDayId ? await save() : day.value
  if (!saved?.scheduleDayId) return
  busy.value = true
  try {
    day.value = await adminApi.publishDay(saved.scheduleDayId)
    message.value = { tone: 'success', text: `게시했습니다. ${publishTime.value} 이후 학생 홈에 나타납니다.` }
    await loadMonth()
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e, '게시하지 못했습니다.') }
  } finally {
    busy.value = false
  }
}

async function cancelPublish() {
  if (!day.value?.scheduleDayId) return
  busy.value = true
  try {
    day.value = await adminApi.cancelDay(day.value.scheduleDayId)
    confirmCancel.value = false
    message.value = { tone: 'success', text: '게시를 취소했습니다. 학생 홈에서 바로 사라집니다.' }
    await loadMonth()
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  } finally {
    busy.value = false
  }
}

// ---------------------------------------------------------------- 스케줄 가능 콘텐츠 검색
const subjects = ref<Subject[]>([])
const search = reactive({ subjectId: null as number | null, keyword: '' })
const candidates = ref<Schedulable[]>([])
const searching = ref(false)

async function loadSubjects() {
  subjects.value = await adminApi.subjects({ grade: grade.value }).catch(() => [])
}
watch(grade, () => {
  search.subjectId = null
  candidates.value = []
  loadSubjects()
})

async function find() {
  searching.value = true
  try {
    candidates.value = await adminApi.schedulable({ grade: grade.value, subjectId: search.subjectId, keyword: search.keyword.trim() })
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  } finally {
    searching.value = false
  }
}

// ---------------------------------------------------------------- 미리보기
const preview = ref<SchedulePreview | null>(null)
const previewTextbooks = ref<number[]>([])
const textbookChoices = computed(() => {
  const map = new Map<number, string>()
  for (const i of items.value) if (i.textbookId) map.set(i.textbookId, `${i.subjectName} · ${i.textbookName}`)
  return [...map.entries()].map(([id, label]) => ({ id, label }))
})

async function loadPreview() {
  if (!day.value?.scheduleDayId) return
  try {
    preview.value = await adminApi.schedulePreview(day.value.scheduleDayId, previewTextbooks.value)
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  }
}
</script>

<template>
  <div class="flex flex-col gap-5">
    <PageHeader title="일일 학습 스케줄" description="승인된 콘텐츠만 편성할 수 있습니다. 같은 날 교과서가 다른 챕터를 함께 넣으면 학생은 자기 교과서 항목만 받아요.">
      <SelectField id="sc-grade" v-model="grade" label="학년" compact :options="GRADES" />
    </PageHeader>

    <div class="grid gap-5 xl:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
      <section class="rounded-card border border-line bg-surface p-4 md:p-6">
        <MonthCalendar v-model:month="month" v-model:selected="date" :marks="marks" />
        <p class="mt-3 text-[13px] text-muted">파랑 = 임시 저장, 초록 = 게시, 주황 = 게시 취소, 빨강 = 공휴일(편성은 막지 않음)</p>
      </section>

      <section v-if="date && day" class="flex min-w-0 flex-col gap-4 rounded-card border border-line bg-surface p-5">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <h2 class="text-lg font-bold text-ink">{{ formatDateLong(date) }} · {{ app.label('GRADE', grade) }}</h2>
          <StatusBadge v-if="day.status" :tone="STATUS_TONE[day.status]">{{ app.label('SCHEDULE_STATUS', day.status) }}</StatusBadge>
          <StatusBadge v-else>편성 없음</StatusBadge>
        </div>
        <p v-if="day.holiday" class="text-sm text-danger">공휴일 · {{ day.holiday.name }}</p>
        <p v-if="day.publishedAt" class="text-[13px] text-muted">게시 {{ formatDateTime(day.publishedAt) }}</p>

        <ol class="flex flex-col divide-y divide-line rounded-control border border-line">
          <li v-if="!items.length" class="px-4 py-6 text-center text-sm text-muted">편성된 콘텐츠가 없습니다. 아래에서 검색해 추가하세요.</li>
          <li v-for="(i, idx) in items" :key="i.chapterId" class="flex flex-wrap items-center gap-2 px-3 py-2.5">
            <span class="w-6 text-center text-sm text-muted tabular-nums">{{ idx + 1 }}</span>
            <div class="flex min-w-0 flex-1 flex-col">
              <span class="text-[13px] text-muted">{{ i.subjectName }} · {{ i.textbookName ?? '공통' }} · v{{ i.version }}</span>
              <span class="font-medium text-ink">{{ i.chapterTitle }}</span>
            </div>
            <StatusBadge v-if="!i.schedulable" tone="danger">편성 불가(사용 중지 등)</StatusBadge>
            <button type="button" class="size-8 rounded-control border border-line text-sm disabled:opacity-30" :disabled="idx === 0" :aria-label="`${i.chapterTitle} 위로`" @click="move(idx, -1)">↑</button>
            <button type="button" class="size-8 rounded-control border border-line text-sm disabled:opacity-30" :disabled="idx === items.length - 1" :aria-label="`${i.chapterTitle} 아래로`" @click="move(idx, 1)">↓</button>
            <button type="button" class="text-sm text-danger" @click="removeItem(idx)">빼기</button>
          </li>
        </ol>

        <div class="flex flex-wrap items-end gap-3">
          <div class="w-36"><FormField id="sc-time" v-model="publishTime" label="공개 시간" type="time" @update:model-value="dirty = true" /></div>
          <BaseButton variant="secondary" :loading="busy" @click="save">{{ day.status === 'PUBLISHED' ? '수정 저장' : '임시 저장' }}</BaseButton>
          <BaseButton v-if="day.status !== 'PUBLISHED'" :loading="busy" :disabled="!items.length" @click="publish">게시</BaseButton>
          <BaseButton v-else variant="danger" :disabled="busy" @click="confirmCancel = true">게시 취소</BaseButton>
          <span v-if="dirty" class="text-[13px] text-warning">저장하지 않은 변경이 있습니다</span>
        </div>
        <AlertBox v-if="message" :tone="message.tone">{{ message.text }}</AlertBox>

        <details class="rounded-control border border-line p-3">
          <summary class="cursor-pointer text-sm font-bold text-ink">스케줄 가능 콘텐츠 검색</summary>
          <form class="mt-3 flex flex-wrap items-end gap-2" @submit.prevent="find">
            <SelectField id="sc-subject" v-model="search.subjectId" label="과목" compact
              :options="[{ value: null, label: '전체' }, ...subjects.map((s) => ({ value: s.subjectId, label: s.name }))]" />
            <label class="flex flex-col gap-1 text-xs text-muted">챕터명
              <input v-model="search.keyword" class="h-10 w-44 rounded-control border border-line-strong bg-surface px-2.5 text-sm text-ink" />
            </label>
            <BaseButton type="submit" variant="secondary" :loading="searching">검색</BaseButton>
          </form>
          <ul class="mt-3 flex max-h-72 flex-col divide-y divide-line overflow-y-auto">
            <li v-for="c in candidates" :key="c.chapterId" class="flex items-center gap-2 py-2">
              <div class="flex min-w-0 flex-1 flex-col">
                <span class="text-[13px] text-muted">{{ c.subjectName }} · {{ c.textbookName ?? '공통' }} · v{{ c.version }} · 기초 {{ c.checkCount }}/기본 {{ c.basicCount }}/심화 {{ c.advancedCount }}</span>
                <span class="text-sm text-ink">{{ c.chapterTitle }}</span>
              </div>
              <BaseButton variant="secondary" :disabled="items.some((i) => i.chapterId === c.chapterId)" @click="add(c)">추가</BaseButton>
            </li>
            <li v-if="!candidates.length" class="py-3 text-center text-sm text-muted">검색 결과가 없습니다. 승인된 콘텐츠만 나옵니다.</li>
          </ul>
        </details>

        <details v-if="day.scheduleDayId" class="rounded-control border border-line p-3">
          <summary class="cursor-pointer text-sm font-bold text-ink">학생 화면 미리보기(교과서 선택)</summary>
          <div class="mt-3 flex flex-wrap items-center gap-3">
            <label v-for="t in textbookChoices" :key="t.id" class="flex items-center gap-1.5 text-sm">
              <input v-model="previewTextbooks" type="checkbox" :value="t.id" class="accent-primary" />{{ t.label }}
            </label>
            <BaseButton variant="secondary" @click="loadPreview">미리보기</BaseButton>
          </div>
          <div v-if="preview" class="mt-3 flex flex-col gap-2 rounded-control bg-canvas p-3">
            <p class="text-sm text-muted">이 교과서를 고른 학생은 {{ preview.itemCount }}개 항목을 받습니다(공통 챕터 포함, 사용 중지 제외).</p>
            <div v-for="(list, subject) in preview.itemsBySubject" :key="subject">
              <p class="text-sm font-bold text-ink">{{ subject }}</p>
              <ul class="ml-4 list-disc text-sm text-body">
                <li v-for="p in list" :key="p.scheduleItemId">{{ p.chapterTitle }} <span class="text-muted">({{ p.textbookName ?? '공통' }})</span></li>
              </ul>
            </div>
          </div>
        </details>
      </section>
    </div>

    <ConfirmDialog v-model:open="confirmCancel" title="게시를 취소할까요?" tone="danger" confirm-label="게시 취소" :loading="busy" @confirm="cancelPublish">
      학생 홈에서 바로 사라집니다. 이미 제출된 풀이 기록은 그대로 남아요.
    </ConfirmDialog>
  </div>
</template>
