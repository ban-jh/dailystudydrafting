<script setup lang="ts">
/** ST-06 내 학습 결과: 날짜 최신순, 20건 단위. 선택하면 ST-05. */
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import DataTable, { type DataTableColumn } from '@shared/components/DataTable.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import PaginationBar from '@shared/components/PaginationBar.vue'
import { useLoader } from '@shared/composables/useLoader'
import { QUESTION_SET_LABEL, formatDateTime } from '@shared/utils/format'
import { studentApi } from '@/api'

const router = useRouter()
const page = ref(1)
const { data, loading, error, reload } = useLoader(() => studentApi.attempts(page.value))
watch(page, reload)

const columns: DataTableColumn[] = [
  { key: 'submittedAt', label: '풀이 날짜', width: '160px' },
  { key: 'subjectName', label: '과목' },
  { key: 'chapterTitle', label: '챕터' },
  { key: 'questionSet', label: '유형', align: 'center' },
  { key: 'score', label: '점수', align: 'right' },
]
</script>

<template>
  <div class="flex flex-col gap-6">
    <PageHeader title="내 학습 결과" description="푼 기록을 최신순으로 보여줍니다. 기록을 누르면 문항별 결과를 볼 수 있어요." />
    <DataTable :columns="columns" :rows="(data?.items ?? [])" row-key="attemptId" clickable
      :loading="loading" :error="error" :caption="data ? `전체 ${data.totalCount}건` : undefined"
      empty-title="아직 푼 기록이 없습니다" empty-description="오늘의 학습에서 첫 문제를 풀어 보세요."
      @row-click="(r) => router.push(`/student/results/${r.attemptId}`)" @retry="reload">
      <template #cell-submittedAt="{ row }">{{ formatDateTime(row.submittedAt) }}</template>
      <template #cell-questionSet="{ row }">{{ QUESTION_SET_LABEL[row.questionSet] }}</template>
      <template #cell-score="{ row }"><strong class="text-ink">{{ row.score }}점</strong> <span class="text-muted">({{ row.correctCount }}/{{ row.totalCount }})</span></template>
      <template #empty-actions>
        <RouterLink to="/student/home" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">학습 홈</RouterLink>
      </template>
      <template #footer><PaginationBar v-model:page="page" :total-pages="data?.totalPages ?? 0" /></template>
    </DataTable>
  </div>
</template>
