<script setup lang="ts">
/**
 * PA-01 자녀 학습 결과: 자녀 선택, 풀이 목록(날짜·과목·챕터·유형·맞힌 수·점수), 기간 필터.
 * 답안과 문항별 정오는 보여주지 않는다(서버도 내려주지 않는다). 별도 상세 화면은 없다.
 */
import { reactive, ref, watch } from 'vue'
import DataTable, { type DataTableColumn } from '@shared/components/DataTable.vue'
import FormField from '@shared/components/FormField.vue'
import LoadState from '@shared/components/LoadState.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import PaginationBar from '@shared/components/PaginationBar.vue'
import StateMessage from '@shared/components/StateMessage.vue'
import TabBar from '@shared/components/TabBar.vue'
import { useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { QUESTION_SET_LABEL, formatDate } from '@shared/utils/format'
import { parentApi } from '@/api'

const app = useAppStore()
const children = useLoader(() => parentApi.children())
const childId = ref('')
const page = ref(1)
const filter = reactive({ from: '', to: '' })

const attempts = useLoader(() => parentApi.childAttempts(Number(childId.value), {
  page: page.value, ...(filter.from ? { from: filter.from } : {}), ...(filter.to ? { to: filter.to } : {}),
}), { immediate: false })

watch(() => children.data.value, (list) => {
  if (list?.length) childId.value = String(list[0].studentId)
})
watch(childId, () => {
  page.value = 1
  attempts.load()
})
watch(page, () => attempts.load())

function applyFilter() {
  page.value = 1
  attempts.load()
}

const columns: DataTableColumn[] = [
  { key: 'submittedDate', label: '풀이 날짜', width: '120px' },
  { key: 'subjectName', label: '과목' },
  { key: 'chapterTitle', label: '챕터' },
  { key: 'questionSet', label: '유형', align: 'center' },
  { key: 'correct', label: '맞힌 수', align: 'center' },
  { key: 'score', label: '점수', align: 'right' },
]
</script>

<template>
  <div class="flex flex-col gap-6">
    <PageHeader title="자녀 학습 결과" description="자녀가 푼 날짜·과목·챕터와 점수를 보여드립니다. 답안과 문항별 정오는 보이지 않아요." />

    <LoadState :loading="children.loading.value" :error="children.error.value" :ready="!!children.data.value" @retry="children.reload">
      <StateMessage v-if="!children.data.value?.length" title="연결된 자녀가 없습니다"
        description="자녀에게 받은 연결 코드를 입력하고, 자녀가 승인하면 학습 결과를 볼 수 있어요.">
        <RouterLink to="/parent/settings" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">자녀 연결하기</RouterLink>
      </StateMessage>

      <template v-else>
        <TabBar v-model="childId" label="자녀 선택"
          :tabs="children.data.value.map((c) => ({ key: String(c.studentId), label: `${c.name}${c.grade ? ' · ' + app.label('GRADE', c.grade) : ''}` }))" />

        <DataTable :columns="columns" :rows="(attempts.data.value?.items ?? [])" row-key="attemptId"
          :loading="attempts.loading.value" :error="attempts.error.value"
          :caption="attempts.data.value ? `전체 ${attempts.data.value.totalCount}건` : undefined"
          empty-title="아직 푼 기록이 없습니다" @retry="attempts.reload">
          <template #filters>
            <form class="flex flex-wrap items-end gap-3" @submit.prevent="applyFilter">
              <div class="w-40"><FormField id="pr-from" v-model="filter.from" label="시작일" type="date" /></div>
              <div class="w-40"><FormField id="pr-to" v-model="filter.to" label="종료일" type="date" /></div>
              <button type="submit" class="h-12 rounded-button border border-line-strong bg-surface px-4 text-sm">조회</button>
            </form>
          </template>
          <template #cell-submittedDate="{ row }">{{ formatDate(row.submittedDate) }}</template>
          <template #cell-questionSet="{ row }">{{ QUESTION_SET_LABEL[row.questionSet] }}</template>
          <template #cell-correct="{ row }">{{ row.correctCount }} / {{ row.totalCount }}</template>
          <template #cell-score="{ row }"><strong class="text-ink">{{ row.score }}점</strong></template>
          <template #footer><PaginationBar v-model:page="page" :total-pages="attempts.data.value?.totalPages ?? 0" /></template>
        </DataTable>
      </template>
    </LoadState>
  </div>
</template>
