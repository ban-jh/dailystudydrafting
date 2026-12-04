<script setup lang="ts">
/**
 * ST-01 오늘의 학습. 상태별 화면: 동의 대기 / 수강 과목 미등록 / 편성 없음 / 학습 목록.
 * 진도율·통계·최근 결과 위젯은 두지 않는다(11_화면컨텐츠 4장).
 */
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import LoadState from '@shared/components/LoadState.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import StateMessage from '@shared/components/StateMessage.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import { useLoader } from '@shared/composables/useLoader'
import { formatDateLong, formatMonthDay } from '@shared/utils/format'
import { studentApi, type TodayItem } from '@/api'

const router = useRouter()
const { data, loading, error, reload } = useLoader(() => studentApi.today())

const EVENT_LABEL: Record<string, string> = { VACATION: '방학 중', SCHOOL_HOLIDAY: '학교 휴일', MIDTERM: '중간고사', FINAL: '기말고사' }

const nextItem = computed(() => data.value?.items.find((i) => !i.completed) ?? data.value?.items[0])

function open(item: TodayItem) {
  router.push({ path: `/student/chapters/${item.chapterId}`, query: { item: String(item.scheduleItemId) } })
}
</script>

<template>
  <div class="flex flex-col gap-6">
    <PageHeader title="오늘의 학습" :eyebrow="data ? formatDateLong(data.date) : ''">
      <RouterLink to="/student/courses"
        class="inline-flex h-12 items-center rounded-button border border-line-strong bg-surface px-[18px] text-[15px]">과목 직접 선택</RouterLink>
    </PageHeader>

    <LoadState :loading="loading" :error="error" :ready="!!data" @retry="reload">
      <template v-if="data">
        <div v-if="data.events.length || data.holidayName" class="flex flex-col gap-2">
          <AlertBox v-for="e in data.events" :key="e.title + e.startDate" tone="info">
            <strong>{{ EVENT_LABEL[e.eventType] ?? '일정' }}</strong> · {{ e.title }}
            ({{ formatMonthDay(e.startDate) }} ~ {{ formatMonthDay(e.endDate) }}).
            <span v-if="e.eventType === 'VACATION' || e.eventType === 'SCHOOL_HOLIDAY'">오늘 학습은 그대로 준비되어 있어요. 쉬고 싶으면 학습 일정에서 날짜를 옮기세요.</span>
          </AlertBox>
          <AlertBox v-if="data.holidayName" tone="info">오늘은 {{ data.holidayName }}입니다.</AlertBox>
        </div>

        <StateMessage v-if="data.state === 'CONSENT_PENDING'" title="보호자 동의 후 학습할 수 있어요"
          description="만 14세 미만은 보호자 동의가 필요합니다. 연결 코드를 발급해 보호자에게 전달하고, 보호자가 동의하면 학습을 시작할 수 있어요.">
          <RouterLink to="/student/profile#guardians" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">보호자 연결 코드 발급</RouterLink>
        </StateMessage>

        <StateMessage v-else-if="data.state === 'NO_COURSE'" title="수강 과목과 교과서를 등록하세요"
          description="학교에서 쓰는 교과서를 등록하면 그 교과서 순서에 맞춘 학습이 매일 준비됩니다.">
          <RouterLink to="/student/profile#courses" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">과목 등록</RouterLink>
        </StateMessage>

        <StateMessage v-else-if="data.state === 'EMPTY'" title="오늘 편성된 학습이 없습니다"
          description="공개된 챕터를 골라 스스로 공부할 수 있어요.">
          <RouterLink to="/student/courses" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">과목 선택</RouterLink>
        </StateMessage>

        <section v-else class="flex flex-col gap-4">
          <div class="flex flex-wrap items-center justify-between gap-3 rounded-card border border-line bg-surface px-5 py-4">
            <p class="text-[15px] text-body">
              오늘 할 학습 <strong class="text-ink tabular-nums">{{ data.items.length }}개</strong> 중
              <strong class="text-primary tabular-nums">{{ data.completedCount }}개</strong> 완료
            </p>
            <BaseButton v-if="nextItem" size="lg" @click="open(nextItem)">
              {{ data.completedCount === 0 ? '오늘 학습 시작' : data.completedCount === data.items.length ? '다시 학습하기' : '이어서 학습하기' }}
            </BaseButton>
          </div>

          <ol class="flex flex-col gap-3">
            <li v-for="(item, i) in data.items" :key="item.scheduleItemId">
              <button type="button" @click="open(item)"
                class="flex w-full items-center gap-4 rounded-card border border-line bg-surface px-5 py-4 text-left transition-colors hover:border-primary">
                <span class="flex size-9 shrink-0 items-center justify-center rounded-full text-sm font-bold tabular-nums"
                  :class="item.completed ? 'bg-success text-white' : 'bg-primary-soft text-primary'"
                  :aria-label="item.completed ? '완료' : `${i + 1}번째`">
                  <svg v-if="item.completed" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" aria-hidden="true"><path d="M5 12l5 5L20 7" /></svg>
                  <template v-else>{{ i + 1 }}</template>
                </span>
                <span class="flex min-w-0 flex-1 flex-col gap-1">
                  <span class="flex flex-wrap items-center gap-2 text-[13px] text-muted">
                    {{ item.subjectName }} · {{ item.textbookName ?? '공통' }}
                    <StatusBadge v-if="item.moved && item.originalDate" tone="primary">{{ formatMonthDay(item.originalDate) }}에서 옮김</StatusBadge>
                  </span>
                  <span class="truncate text-[17px] font-bold text-ink">{{ item.chapterTitle }}</span>
                  <span class="text-[13px] text-muted tabular-nums">학습자료 {{ item.materialCount }}개 · 문제 {{ item.questionCount }}문항</span>
                </span>
                <StatusBadge :tone="item.completed ? 'success' : 'neutral'">{{ item.completed ? '완료' : '학습 전' }}</StatusBadge>
              </button>
            </li>
          </ol>
          <p class="text-[13px] text-muted">챕터 학습 후 기본 문제를 제출하면 완료로 표시됩니다.</p>
        </section>
      </template>
    </LoadState>
  </div>
</template>
