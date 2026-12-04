<script setup lang="ts">
/**
 * ST-08 학습 일정: 월간 달력(배정 학습·학생 일정·공휴일), 방학·학교 휴일·시험 일정 관리,
 * 배정 학습의 개인 학습일 옮기기·되돌리기. 관리자 스케줄과 콘텐츠는 바뀌지 않는다.
 */
import { computed, reactive, ref, watch } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import BaseModal from '@shared/components/BaseModal.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import FormField from '@shared/components/FormField.vue'
import LoadState from '@shared/components/LoadState.vue'
import MonthCalendar, { type CalendarMark } from '@shared/components/MonthCalendar.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import SelectField from '@shared/components/SelectField.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { toIsoDate } from '@shared/utils/calendar'
import { formatDateLong, formatMonthDay } from '@shared/utils/format'
import { studentApi, type CalendarItem, type StudentEvent, type SubjectView } from '@/api'

const EVENT_LABEL: Record<string, string> = { VACATION: '방학', SCHOOL_HOLIDAY: '학교 휴일', MIDTERM: '중간고사', FINAL: '기말고사' }

const month = ref(toIsoDate(new Date()).slice(0, 7))
const selected = ref<string | null>(toIsoDate(new Date()))
const { data, loading, error, reload } = useLoader(() => studentApi.calendar(month.value))
watch(month, reload)
const subjects = useLoader(() => studentApi.subjects())

function eachDate(start: string, end: string): string[] {
  const out: string[] = []
  const d = new Date(start)
  const last = new Date(end)
  while (d <= last && out.length < 400) {
    out.push(toIsoDate(d))
    d.setDate(d.getDate() + 1)
  }
  return out
}

const marks = computed<Record<string, CalendarMark[]>>(() => {
  const m: Record<string, CalendarMark[]> = {}
  const add = (date: string, mark: CalendarMark) => (m[date] ??= []).push(mark)
  for (const h of data.value?.holidays ?? []) add(h.date, { label: h.name, tone: 'holiday' })
  for (const e of data.value?.events ?? []) {
    for (const d of eachDate(e.startDate, e.endDate)) {
      add(d, { label: e.title, tone: e.eventType === 'MIDTERM' || e.eventType === 'FINAL' ? 'exam' : 'event' })
    }
  }
  for (const i of data.value?.items ?? []) add(i.date, { label: `${i.subjectName} ${i.chapterTitle}`, tone: 'schedule' })
  return m
})

const dayItems = computed(() => (data.value?.items ?? []).filter((i) => i.date === selected.value))
const dayEvents = computed(() => (data.value?.events ?? []).filter((e) => selected.value && e.startDate <= selected.value && e.endDate >= selected.value))
const dayHolidays = computed(() => (data.value?.holidays ?? []).filter((h) => h.date === selected.value))

// ---------------------------------------------------------------- 일정 등록·수정
const eventOpen = ref(false)
const editing = ref<StudentEvent | null>(null)
const eventForm = reactive({ eventType: 'VACATION', title: '', startDate: '', endDate: '', subjectIds: [] as number[] })
const eventError = ref('')
const savingEvent = ref(false)
const deleteTarget = ref<StudentEvent | null>(null)
const isExam = computed(() => eventForm.eventType === 'MIDTERM' || eventForm.eventType === 'FINAL')

function openEvent(e?: StudentEvent) {
  editing.value = e ?? null
  Object.assign(eventForm, e
    ? { eventType: e.eventType, title: e.title, startDate: e.startDate, endDate: e.endDate, subjectIds: [...e.subjectIds] }
    : { eventType: 'VACATION', title: '', startDate: selected.value ?? '', endDate: selected.value ?? '', subjectIds: [] })
  eventError.value = ''
  eventOpen.value = true
}

async function saveEvent() {
  eventError.value = ''
  if (!eventForm.title.trim() || !eventForm.startDate || !eventForm.endDate) {
    eventError.value = '일정명과 기간을 입력하세요.'
    return
  }
  if (eventForm.endDate < eventForm.startDate) {
    eventError.value = '종료일은 시작일보다 빠를 수 없습니다.'
    return
  }
  savingEvent.value = true
  const body = { ...eventForm, title: eventForm.title.trim(), subjectIds: isExam.value ? eventForm.subjectIds : [] }
  try {
    if (editing.value) await studentApi.updateEvent(editing.value.eventId, body)
    else await studentApi.createEvent(body)
    eventOpen.value = false
    await reload()
  } catch (e) {
    eventError.value = errorMessage(e, '저장하지 못했습니다.')
  } finally {
    savingEvent.value = false
  }
}

async function removeEvent() {
  if (!deleteTarget.value) return
  savingEvent.value = true
  try {
    await studentApi.deleteEvent(deleteTarget.value.eventId)
    deleteTarget.value = null
    await reload()
  } finally {
    savingEvent.value = false
  }
}

// ---------------------------------------------------------------- 학습일 옮기기
const moveTarget = ref<CalendarItem | null>(null)
const moveDate = ref('')
const moveError = ref('')
const moving = ref(false)
const actionError = ref('')

function openMove(item: CalendarItem) {
  moveTarget.value = item
  moveDate.value = data.value?.today ?? ''
  moveError.value = ''
}

async function move() {
  if (!moveTarget.value || !moveDate.value) return
  moving.value = true
  moveError.value = ''
  try {
    await studentApi.moveItem(moveTarget.value.scheduleItemId, moveDate.value)
    moveTarget.value = null
    selected.value = moveDate.value
    month.value = moveDate.value.slice(0, 7)
    await reload()
  } catch (e) {
    moveError.value = errorMessage(e, '옮기지 못했습니다.')
  } finally {
    moving.value = false
  }
}

async function revert(item: CalendarItem) {
  actionError.value = ''
  try {
    await studentApi.revertItem(item.scheduleItemId)
    await reload()
  } catch (e) {
    actionError.value = errorMessage(e)
  }
}

function subjectName(id: number) {
  return (subjects.data.value as SubjectView[] | null)?.find((s) => s.subjectId === id)?.subjectName ?? `과목 ${id}`
}
</script>

<template>
  <div class="flex flex-col gap-6">
    <PageHeader title="학습 일정" description="방학·학교 휴일·시험 일정을 등록하고, 배정된 학습을 쉬고 싶은 날은 다른 날로 옮길 수 있어요.">
      <BaseButton @click="openEvent()">일정 등록</BaseButton>
    </PageHeader>

    <div class="grid gap-6 lg:grid-cols-[minmax(0,1fr)_340px]">
      <section class="rounded-card border border-line bg-surface p-4 md:p-6">
        <LoadState :loading="loading" :error="error" :ready="!!data" @retry="reload">
          <MonthCalendar v-model:month="month" v-model:selected="selected" :marks="marks" :today="data?.today" />
        </LoadState>
      </section>

      <aside class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5" aria-live="polite">
        <h2 class="text-lg font-bold text-ink">{{ selected ? formatDateLong(selected) : '날짜를 고르세요' }}</h2>
        <p v-for="h in dayHolidays" :key="h.name" class="text-sm text-danger">공휴일 · {{ h.name }}</p>

        <div class="flex flex-col gap-2">
          <h3 class="text-sm font-bold text-muted">배정 학습</h3>
          <p v-if="!dayItems.length" class="text-sm text-muted">배정된 학습이 없습니다.</p>
          <article v-for="i in dayItems" :key="i.scheduleItemId" class="flex flex-col gap-2 rounded-control border border-line p-3">
            <div class="flex items-start justify-between gap-2">
              <div class="min-w-0">
                <p class="text-[13px] text-muted">{{ i.subjectName }} · {{ i.textbookName ?? '공통' }}</p>
                <p class="font-medium text-ink">{{ i.chapterTitle }}</p>
              </div>
              <StatusBadge :tone="i.completed ? 'success' : 'neutral'">{{ i.completed ? '완료' : '학습 전' }}</StatusBadge>
            </div>
            <p v-if="i.moved" class="text-[13px] text-primary">원래 {{ formatMonthDay(i.originalDate) }} 학습을 옮겼어요</p>
            <div class="flex flex-wrap gap-2">
              <BaseButton v-if="i.movable" variant="secondary" @click="openMove(i)">다른 날로 옮기기</BaseButton>
              <BaseButton v-if="i.moved" variant="secondary" @click="revert(i)">원래 날짜로</BaseButton>
            </div>
          </article>
          <AlertBox v-if="actionError" tone="error">{{ actionError }}</AlertBox>
        </div>

        <div class="flex flex-col gap-2">
          <h3 class="text-sm font-bold text-muted">내 일정</h3>
          <p v-if="!dayEvents.length" class="text-sm text-muted">등록한 일정이 없습니다.</p>
          <article v-for="e in dayEvents" :key="e.eventId" class="flex flex-col gap-1.5 rounded-control border border-line p-3">
            <p class="font-medium text-ink"><StatusBadge :tone="e.eventType === 'MIDTERM' || e.eventType === 'FINAL' ? 'warning' : 'success'">{{ EVENT_LABEL[e.eventType] }}</StatusBadge> {{ e.title }}</p>
            <p class="text-[13px] text-muted">{{ formatMonthDay(e.startDate) }} ~ {{ formatMonthDay(e.endDate) }}
              <template v-if="e.subjectIds.length"> · {{ e.subjectIds.map(subjectName).join(', ') }}</template></p>
            <div class="flex gap-2">
              <button type="button" class="text-sm text-primary" @click="openEvent(e)">수정</button>
              <button type="button" class="text-sm text-danger" @click="deleteTarget = e">삭제</button>
            </div>
          </article>
        </div>
      </aside>
    </div>

    <BaseModal v-model:open="eventOpen" :title="editing ? '일정 수정' : '일정 등록'" width="md">
      <form id="event-form" class="flex flex-col gap-4" novalidate @submit.prevent="saveEvent">
        <SelectField id="ev-type" v-model="eventForm.eventType" label="구분" required
          :options="Object.entries(EVENT_LABEL).map(([value, label]) => ({ value, label }))" />
        <FormField id="ev-title" v-model="eventForm.title" label="일정명" required :maxlength="100" placeholder="예) 겨울방학" />
        <div class="grid grid-cols-2 gap-3">
          <FormField id="ev-start" v-model="eventForm.startDate" label="시작일" type="date" required />
          <FormField id="ev-end" v-model="eventForm.endDate" label="종료일" type="date" required />
        </div>
        <fieldset v-if="isExam" class="flex flex-col gap-2">
          <legend class="mb-1 text-sm font-medium text-ink">시험 과목</legend>
          <label v-for="s in subjects.data.value ?? []" :key="s.subjectId" class="flex items-center gap-2 text-[15px]">
            <input v-model="eventForm.subjectIds" type="checkbox" :value="s.subjectId" class="size-4 accent-primary" /> {{ s.subjectName }}
          </label>
          <p v-if="!subjects.data.value?.length" class="text-sm text-muted">수강 과목을 등록하면 고를 수 있어요.</p>
        </fieldset>
        <AlertBox v-if="eventError" tone="error">{{ eventError }}</AlertBox>
      </form>
      <template #actions>
        <BaseButton variant="secondary" block @click="eventOpen = false">취소</BaseButton>
        <BaseButton type="submit" form="event-form" block :loading="savingEvent">저장</BaseButton>
      </template>
    </BaseModal>

    <BaseModal :open="!!moveTarget" title="학습일 옮기기" @update:open="(v) => { if (!v) moveTarget = null }">
      <p class="mb-3">{{ moveTarget?.chapterTitle }} 학습을 옮길 날짜를 고르세요. 오늘부터 90일 안의 날짜로 옮길 수 있어요.</p>
      <FormField id="mv-date" v-model="moveDate" label="옮길 날짜" type="date" />
      <AlertBox v-if="moveError" tone="error" class="mt-3">{{ moveError }}</AlertBox>
      <template #actions>
        <BaseButton variant="secondary" block @click="moveTarget = null">취소</BaseButton>
        <BaseButton block :loading="moving" @click="move">옮기기</BaseButton>
      </template>
    </BaseModal>

    <ConfirmDialog :open="!!deleteTarget" title="일정을 삭제할까요?" confirm-label="삭제" tone="danger" :loading="savingEvent"
      @update:open="(v) => { if (!v) deleteTarget = null }" @confirm="removeEvent">
      {{ deleteTarget?.title }} 일정을 삭제합니다.
    </ConfirmDialog>
  </div>
</template>
