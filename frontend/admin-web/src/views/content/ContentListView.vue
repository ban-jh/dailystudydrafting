<script setup lang="ts">
/**
 * AD-01 학습 정보 목록. 상태 필터가 검수 대기열 역할을 한다.
 * 상태: 생성 중(AI 작업), 누락 있음(필수 구성), 나머지는 최신 버전의 검수 상태.
 */
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import DataTable, { type DataTableColumn } from '@shared/components/DataTable.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import PaginationBar from '@shared/components/PaginationBar.vue'
import SelectField from '@shared/components/SelectField.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import { useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { formatDate } from '@shared/utils/format'
import { GRADES, REVIEW_TONE, adminApi, type Subject, type Textbook } from '@/api'

const STATUS_FILTERS = [
  { code: '', label: '전체' },
  { code: 'NONE', label: '콘텐츠 없음' },
  { code: 'GENERATING', label: '생성 중' },
  { code: 'INCOMPLETE', label: '누락 있음' },
  { code: 'REVIEW_PENDING', label: '검수 대기' },
  { code: 'REJECTED', label: '반려' },
  { code: 'APPROVED', label: '승인' },
  { code: 'SUSPENDED', label: '사용 중지' },
  { code: 'SCHEDULABLE', label: '스케줄 가능' },
]

const app = useAppStore()
const router = useRouter()
const filter = reactive({ grade: '', subjectId: null as number | null, textbookId: null as number | null, status: '', keyword: '' })
const page = ref(1)
const subjects = ref<Subject[]>([])
const textbooks = ref<Textbook[]>([])

const { data, loading, error, reload } = useLoader(() => adminApi.contents({ ...filter, page: page.value }))

watch(() => filter.grade, async (grade) => {
  filter.subjectId = null
  subjects.value = grade ? await adminApi.subjects({ grade }) : []
})
watch(() => filter.subjectId, async (id) => {
  filter.textbookId = null
  textbooks.value = id ? await adminApi.textbooks(id) : []
})
watch(() => [filter.grade, filter.subjectId, filter.textbookId, filter.status], () => {
  page.value = 1
  reload()
})
watch(page, reload)

const subjectOptions = computed(() => [{ value: null, label: '전체' }, ...subjects.value.map((s) => ({ value: s.subjectId, label: s.name }))])
const textbookOptions = computed(() => [{ value: null, label: '전체' }, ...textbooks.value.map((t) => ({ value: t.textbookId, label: `${t.publisher} ${t.name}` }))])

const columns: DataTableColumn[] = [
  { key: 'chapterTitle', label: '챕터' },
  { key: 'subjectName', label: '과목·교과서' },
  { key: 'version', label: '버전', align: 'center' },
  { key: 'materialCount', label: '자료', align: 'center' },
  { key: 'questions', label: '문항 기초/기본/심화', align: 'center' },
  { key: 'aiStatus', label: 'AI', align: 'center' },
  { key: 'reviewStatus', label: '검수', align: 'center' },
  { key: 'schedulable', label: '스케줄', align: 'center' },
  { key: 'updatedAt', label: '수정일', width: '110px' },
]
</script>

<template>
  <div class="flex flex-col gap-5">
    <PageHeader title="학습 정보 목록" description="챕터별 콘텐츠 준비 상태입니다. 상태 필터로 검수할 콘텐츠를 모아 볼 수 있어요.">
      <RouterLink to="/admin/subjects" class="inline-flex h-11 items-center rounded-button border border-line-strong bg-surface px-4 text-sm">과목·교과서·챕터 관리</RouterLink>
    </PageHeader>

    <DataTable :columns="columns" :rows="data?.items ?? []" row-key="chapterId" clickable :loading="loading" :error="error"
      :caption="data ? `챕터 ${data.totalCount}개` : undefined" empty-title="조건에 맞는 챕터가 없습니다"
      empty-description="과목·교과서·챕터 관리에서 챕터를 등록하세요."
      @row-click="(r) => router.push(`/admin/chapters/${r.chapterId}/content`)" @retry="reload">
      <template #filters>
        <section class="flex w-full flex-col gap-3.5 rounded-[14px] border border-line bg-surface px-5 py-[18px]" aria-label="검색 조건">
          <div class="flex flex-wrap items-end gap-2.5">
            <SelectField id="cl-grade" v-model="filter.grade" label="학년" compact :options="[{ value: '', label: '전체' }, ...GRADES]" />
            <SelectField id="cl-subject" v-model="filter.subjectId" label="과목" compact :options="subjectOptions" :disabled="!filter.grade" />
            <SelectField id="cl-textbook" v-model="filter.textbookId" label="교과서" compact :options="textbookOptions" :disabled="!filter.subjectId" />
            <form class="flex items-end gap-2" @submit.prevent="page = 1; reload()">
              <label class="flex flex-col gap-1 text-xs text-muted">챕터명
                <input v-model="filter.keyword" class="h-10 w-48 rounded-control border border-line-strong bg-surface px-2.5 text-sm text-ink" />
              </label>
              <button type="submit" class="h-10 rounded-control border border-line-strong bg-surface px-3 text-sm">검색</button>
            </form>
          </div>
          <div class="flex flex-wrap gap-2" role="group" aria-label="상태">
            <button v-for="s in STATUS_FILTERS" :key="s.code" type="button" :aria-pressed="filter.status === s.code"
              class="h-9 rounded-full px-3.5 text-sm"
              :class="filter.status === s.code ? 'bg-ink text-white' : 'border border-line-strong bg-surface text-ink'"
              @click="filter.status = s.code">{{ s.label }}</button>
          </div>
        </section>
      </template>
      <template #cell-chapterTitle="{ row }"><span class="font-medium text-ink">{{ row.chapterTitle }}</span></template>
      <template #cell-subjectName="{ row }">{{ app.label('GRADE', row.grade) }} {{ row.subjectName }} · {{ row.textbookName ?? '공통' }}</template>
      <template #cell-version="{ row }">{{ row.version ? `v${row.version}` : '-' }}</template>
      <template #cell-questions="{ row }">{{ row.checkCount }} / {{ row.basicCount }} / {{ row.advancedCount }}</template>
      <template #cell-aiStatus="{ row }">
        <StatusBadge v-if="row.aiStatus" :tone="row.aiStatus === 'FAILED' ? 'danger' : row.aiStatus === 'GENERATED' ? 'success' : 'primary'">{{ app.label('AI_STATUS', row.aiStatus) }}</StatusBadge>
        <span v-else class="text-muted">-</span>
      </template>
      <template #cell-reviewStatus="{ row }">
        <div class="flex flex-col items-center gap-1">
          <StatusBadge v-if="row.reviewStatus" :tone="REVIEW_TONE[row.reviewStatus]">{{ app.label('REVIEW_STATUS', row.reviewStatus) }}</StatusBadge>
          <StatusBadge v-if="row.completeness === 'INCOMPLETE' && row.reviewStatus !== 'APPROVED'" tone="warning">누락 있음</StatusBadge>
          <span v-if="!row.reviewStatus" class="text-muted">없음</span>
        </div>
      </template>
      <template #cell-schedulable="{ row }">
        <StatusBadge :tone="row.schedulable ? 'success' : 'neutral'">{{ row.schedulable ? '가능' : '불가' }}</StatusBadge>
      </template>
      <template #cell-updatedAt="{ row }">{{ formatDate(row.updatedAt) }}</template>
      <template #footer><PaginationBar v-model:page="page" :total-pages="data?.totalPages ?? 0" /></template>
    </DataTable>
  </div>
</template>
