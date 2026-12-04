<script setup lang="ts">
import { ref } from 'vue'
import DataTable, { type DataTableColumn } from '@shared/components/DataTable.vue'
import PaginationBar from '@shared/components/PaginationBar.vue'

/**
 * AD-01 학습 정보 목록 — 화면 틀(A안).
 * 개발 3단계에서 GET /api/admin/contents 로 목록·상태별 건수를 채운다.
 * 상태 코드: GENERATING=AI 작업 상태, INCOMPLETE=필수 구성, 나머지=REVIEW_STATUS (15_ERD/DDL.sql)
 */
const STATUS_FILTERS = [
  { code: '', label: '전체' },
  { code: 'GENERATING', label: '생성 중' },
  { code: 'INCOMPLETE', label: '누락 있음' },
  { code: 'REVIEW_PENDING', label: '검수 대기' },
  { code: 'REJECTED', label: '반려' },
  { code: 'APPROVED', label: '승인' },
  { code: 'SUSPENDED', label: '사용 중지' },
] as const

const status = ref<string>('')
const page = ref(1)
const columns: DataTableColumn[] = [
  { key: 'chapterName', label: '챕터' },
  { key: 'textbookName', label: '교과서' },
  { key: 'materialCount', label: '학습자료', align: 'center' },
  { key: 'questionCounts', label: '문항 기초/기본/심화', align: 'center' },
  { key: 'aiStatus', label: 'AI', align: 'center' },
  { key: 'reviewStatus', label: '검수', align: 'center' },
  { key: 'schedulable', label: '스케줄', align: 'center' },
  { key: 'updatedAt', label: '수정일', width: '120px' },
]
const rows: Record<string, unknown>[] = []
</script>

<template>
  <div class="flex flex-col gap-5">
    <div class="flex flex-wrap items-center justify-between gap-3">
      <h1 class="text-[26px] font-bold">학습 정보 목록</h1>
      <RouterLink to="/admin/subjects"
        class="inline-flex h-11 items-center rounded-control border border-line-strong bg-surface px-4 text-sm">과목·교과서·챕터 관리</RouterLink>
    </div>

    <section class="flex flex-col gap-3.5 rounded-[14px] border border-line bg-surface px-5 py-[18px]" aria-label="검색 조건">
      <div class="flex flex-wrap gap-2.5">
        <label v-for="f in ['학교급', '학년', '과목', '교과서']" :key="f" class="flex flex-col gap-1 text-xs text-muted">
          {{ f }}
          <select class="h-10 min-w-[120px] rounded-lg border border-line-strong px-2.5 text-sm text-ink"><option>전체</option></select>
        </label>
      </div>
      <div class="flex flex-wrap gap-2" role="group" aria-label="상태">
        <button v-for="s in STATUS_FILTERS" :key="s.code" type="button" :aria-pressed="status === s.code"
          class="h-9 rounded-full px-3.5 text-sm"
          :class="status === s.code ? 'bg-ink text-white' : 'border border-line-strong bg-surface text-ink'"
          @click="status = s.code">{{ s.label }}</button>
      </div>
    </section>

    <DataTable :columns="columns" :rows="rows" row-key="chapterId" clickable
      empty-title="조건에 맞는 콘텐츠가 없습니다"
      empty-description="콘텐츠 API가 연결되면 챕터별 학습자료·문항 수와 검수 상태가 표시됩니다.">
      <template #footer><PaginationBar v-model:page="page" :total-pages="0" /></template>
    </DataTable>
  </div>
</template>
