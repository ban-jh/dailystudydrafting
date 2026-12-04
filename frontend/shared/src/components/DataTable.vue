<script setup lang="ts" generic="T extends object">
/**
 * 목록 화면 공통 표 (12_개발기준: 데이터 테이블(필터·페이지)).
 * - 불러오는 중 / 오류 / 빈 목록 상태를 표 자리에 보여준다.
 * - 셀 내용은 #cell-{key} 슬롯으로 바꿀 수 있다. 예) <template #cell-status="{ row }">
 * - 위쪽 필터는 #filters, 아래 페이지 이동은 PaginationBar 를 #footer 에 넣는다.
 */
import StateMessage from './StateMessage.vue'
import BaseButton from './BaseButton.vue'

export interface DataTableColumn {
  key: string
  label: string
  align?: 'left' | 'center' | 'right'
  /** CSS 너비. 예) '120px', '20%' */
  width?: string
}

const props = withDefaults(
  defineProps<{
    columns: DataTableColumn[]
    rows: T[]
    rowKey: keyof T & string
    /** 표 위 요약. 예) '전체 150건' */
    caption?: string
    loading?: boolean
    /** 오류 메시지가 있으면 오류 상태를 보여준다 */
    error?: string | null
    emptyTitle?: string
    emptyDescription?: string
    /** 행 클릭으로 상세 이동을 허용한다 */
    clickable?: boolean
  }>(),
  { emptyTitle: '표시할 항목이 없습니다.', loading: false, error: null, clickable: false },
)

const emit = defineEmits<{ rowClick: [row: T]; retry: [] }>()

function cell(row: T, key: string): unknown {
  return (row as Record<string, unknown>)[key]
}

const alignClass = { left: 'text-left', center: 'text-center', right: 'text-right' }

function onRowKey(e: KeyboardEvent, row: T) {
  if (props.clickable && (e.key === 'Enter' || e.key === ' ')) {
    e.preventDefault()
    emit('rowClick', row)
  }
}
</script>

<template>
  <section class="flex flex-col gap-4">
    <div v-if="$slots.filters" class="flex flex-wrap items-end gap-3">
      <slot name="filters" />
    </div>

    <div v-if="caption || $slots.actions" class="flex flex-wrap items-center justify-between gap-3">
      <p v-if="caption" class="text-sm text-muted">{{ caption }}</p>
      <div class="flex gap-2"><slot name="actions" /></div>
    </div>

    <StateMessage v-if="error" title="목록을 불러오지 못했습니다." :description="error">
      <BaseButton variant="secondary" @click="emit('retry')">다시 시도</BaseButton>
    </StateMessage>

    <StateMessage v-else-if="!loading && rows.length === 0" :title="emptyTitle" :description="emptyDescription">
      <slot name="empty-actions" />
    </StateMessage>

    <div v-else class="overflow-x-auto rounded-card border border-line bg-surface" :aria-busy="loading || undefined">
      <table class="w-full min-w-[640px] border-collapse text-[14px]">
        <thead class="bg-subtle">
          <tr>
            <th v-for="col in columns" :key="col.key" scope="col" :style="col.width ? { width: col.width } : undefined"
              class="border-b border-line px-4 py-3 text-[13px] font-medium whitespace-nowrap text-muted"
              :class="alignClass[col.align ?? 'left']">
              {{ col.label }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="loading">
            <td :colspan="columns.length" class="px-4 py-10 text-center text-muted">불러오는 중…</td>
          </tr>
          <template v-else>
            <tr v-for="row in rows" :key="String(cell(row, rowKey))"
              :tabindex="clickable ? 0 : undefined"
              class="border-b border-line last:border-b-0"
              :class="clickable ? 'cursor-pointer hover:bg-primary-soft/50 focus-visible:bg-primary-soft/50' : ''"
              @click="clickable && emit('rowClick', row)" @keydown="onRowKey($event, row)">
              <td v-for="col in columns" :key="col.key" class="px-4 py-3 text-body tabular-nums"
                :class="alignClass[col.align ?? 'left']">
                <slot :name="`cell-${col.key}`" :row="row" :value="cell(row, col.key)">{{ cell(row, col.key) ?? '-' }}</slot>
              </td>
            </tr>
          </template>
        </tbody>
      </table>
    </div>

    <slot name="footer" />
  </section>
</template>
