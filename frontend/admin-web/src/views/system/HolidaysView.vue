<script setup lang="ts">
/** AD-11 공휴일 관리: 연도별 법정 공휴일·임시 휴무일 등록·수정·삭제, 적용 여부. AD-06·ST-08 달력에 표시된다. */
import { reactive, ref, watch } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import BaseModal from '@shared/components/BaseModal.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import DataTable, { type DataTableColumn } from '@shared/components/DataTable.vue'
import FormField from '@shared/components/FormField.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import SelectField from '@shared/components/SelectField.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { formatDateLong } from '@shared/utils/format'
import { adminApi, type Holiday } from '@/api'

const thisYear = new Date().getFullYear()
const year = ref(thisYear)
const { data, loading, error, reload } = useLoader(() => adminApi.holidays(year.value))
watch(year, reload)

const form = reactive({ open: false, id: null as number | null, holidayDate: '', name: '', holidayType: 'LEGAL', applyYn: 'Y', saving: false, error: '' })
const deleteTarget = ref<Holiday | null>(null)
const deleting = ref(false)

function open(h?: Holiday) {
  Object.assign(form, { open: true, id: h?.holidayId ?? null, holidayDate: h?.holidayDate ?? `${year.value}-01-01`, name: h?.name ?? '',
    holidayType: h?.holidayType ?? 'LEGAL', applyYn: h?.applyYn ?? 'Y', error: '' })
}

async function save() {
  form.error = ''
  if (!form.holidayDate || !form.name.trim()) {
    form.error = '날짜와 이름을 입력하세요.'
    return
  }
  form.saving = true
  const body = { holidayDate: form.holidayDate, name: form.name.trim(), holidayType: form.holidayType, applyYn: form.applyYn }
  try {
    if (form.id) await adminApi.updateHoliday(form.id, body)
    else await adminApi.createHoliday(body)
    form.open = false
    year.value = Number(form.holidayDate.slice(0, 4))
    await reload()
  } catch (e) {
    form.error = errorMessage(e, '저장하지 못했습니다.')
  } finally {
    form.saving = false
  }
}

async function remove() {
  if (!deleteTarget.value) return
  deleting.value = true
  try {
    await adminApi.deleteHoliday(deleteTarget.value.holidayId)
    deleteTarget.value = null
    await reload()
  } finally {
    deleting.value = false
  }
}

const columns: DataTableColumn[] = [
  { key: 'holidayDate', label: '날짜', width: '200px' }, { key: 'name', label: '이름' },
  { key: 'holidayType', label: '구분', align: 'center' }, { key: 'applyYn', label: '적용', align: 'center' }, { key: 'actions', label: '', align: 'right' },
]
</script>

<template>
  <div class="flex flex-col gap-5">
    <PageHeader title="공휴일 관리" description="관리자 스케줄 달력과 학생 학습 일정에 표시됩니다. 공휴일이어도 편성은 막지 않습니다." />
    <DataTable :columns="columns" :rows="data ?? []" row-key="holidayId" :loading="loading" :error="error"
      :caption="data ? `${year}년 ${data.length}일` : undefined" empty-title="등록된 공휴일이 없습니다" @retry="reload">
      <template #filters>
        <SelectField id="hd-year" v-model="year" label="연도" compact :options="[thisYear - 1, thisYear, thisYear + 1, thisYear + 2].map((y) => ({ value: y, label: `${y}년` }))" />
      </template>
      <template #actions><BaseButton @click="open()">공휴일 등록</BaseButton></template>
      <template #cell-holidayDate="{ row }">{{ formatDateLong(row.holidayDate) }}</template>
      <template #cell-holidayType="{ row }">{{ row.holidayType === 'LEGAL' ? '법정 공휴일' : '임시 휴무일' }}</template>
      <template #cell-applyYn="{ row }"><StatusBadge :tone="row.applyYn === 'Y' ? 'success' : 'neutral'">{{ row.applyYn === 'Y' ? '적용' : '미적용' }}</StatusBadge></template>
      <template #cell-actions="{ row }">
        <button type="button" class="mr-3 text-sm text-primary" @click="open(row)">수정</button>
        <button type="button" class="text-sm text-danger" @click="deleteTarget = row">삭제</button>
      </template>
    </DataTable>

    <BaseModal v-model:open="form.open" :title="form.id ? '공휴일 수정' : '공휴일 등록'">
      <form id="holiday-form" class="flex flex-col gap-4" novalidate @submit.prevent="save">
        <FormField id="hd-date" v-model="form.holidayDate" label="날짜" type="date" required />
        <FormField id="hd-name" v-model="form.name" label="이름" required :maxlength="50" placeholder="예) 개교기념 임시 휴무" />
        <SelectField id="hd-type" v-model="form.holidayType" label="구분" :options="[{ value: 'LEGAL', label: '법정 공휴일' }, { value: 'TEMPORARY', label: '임시 휴무일' }]" />
        <SelectField id="hd-apply" v-model="form.applyYn" label="적용 여부" :options="[{ value: 'Y', label: '적용(달력에 표시)' }, { value: 'N', label: '미적용' }]" />
        <AlertBox v-if="form.error" tone="error">{{ form.error }}</AlertBox>
      </form>
      <template #actions>
        <BaseButton variant="secondary" block @click="form.open = false">취소</BaseButton>
        <BaseButton type="submit" form="holiday-form" block :loading="form.saving">저장</BaseButton>
      </template>
    </BaseModal>

    <ConfirmDialog :open="!!deleteTarget" title="공휴일을 삭제할까요?" tone="danger" confirm-label="삭제" :loading="deleting"
      @update:open="(v) => { if (!v) deleteTarget = null }" @confirm="remove">
      {{ deleteTarget ? formatDateLong(deleteTarget.holidayDate) : '' }} {{ deleteTarget?.name }}
    </ConfirmDialog>
  </div>
</template>
