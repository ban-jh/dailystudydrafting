<script setup lang="ts">
/** AD-07 서비스 설정: 점검 모드·가입 허용·시간대·필수 구성 기준, 공지(작성·게시·종료), 설정 변경 이력, 감사 로그. */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import BaseModal from '@shared/components/BaseModal.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import DataTable, { type DataTableColumn } from '@shared/components/DataTable.vue'
import FormField from '@shared/components/FormField.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import PaginationBar from '@shared/components/PaginationBar.vue'
import SelectField from '@shared/components/SelectField.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import TabBar from '@shared/components/TabBar.vue'
import TextAreaField from '@shared/components/TextAreaField.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { formatDateTime, fromDateTimeInput, toDateTimeInput } from '@shared/utils/format'
import { adminApi, type AuditLog, type Notice } from '@/api'

type Tab = 'settings' | 'notices' | 'history' | 'audit'
const tab = ref<Tab>('settings')
const app = useAppStore()

// ---------------------------------------------------------------- 서비스 설정
const LABELS: Record<string, string> = {
  MAINTENANCE_MODE: '점검 모드', SIGNUP_ENABLED: '신규 가입 허용', TIMEZONE: '기본 시간대',
  MIN_MATERIALS: '필수 구성: 학습자료(건)', MIN_CHECK_QUESTIONS: '필수 구성: 기초 확인(문항)',
  MIN_BASIC_QUESTIONS: '필수 구성: 기본(문항)', MIN_ADVANCED_QUESTIONS: '필수 구성: 심화(문항)',
}
const settings = useLoader(() => adminApi.settings())
const values = reactive<Record<string, string>>({})
const saving = ref(false)
const settingsMessage = ref<{ tone: 'success' | 'error'; text: string } | null>(null)
const maintenanceConfirm = ref(false)

watch(() => settings.data.value, (list) => {
  for (const s of list ?? []) values[s.settingKey] = s.settingValue
})
const changed = computed(() => (settings.data.value ?? []).filter((s) => values[s.settingKey] !== s.settingValue))

function requestSave() {
  const turningOn = changed.value.some((s) => s.settingKey === 'MAINTENANCE_MODE' && values.MAINTENANCE_MODE === 'true')
  if (turningOn) maintenanceConfirm.value = true
  else saveSettings()
}

async function saveSettings() {
  if (!changed.value.length) return
  saving.value = true
  settingsMessage.value = null
  try {
    settings.data.value = await adminApi.updateSettings(Object.fromEntries(changed.value.map((s) => [s.settingKey, values[s.settingKey]])))
    maintenanceConfirm.value = false
    settingsMessage.value = { tone: 'success', text: '저장했습니다. 변경 이력과 감사 로그에 기록됩니다.' }
    await app.loadStatus(true)
  } catch (e) {
    maintenanceConfirm.value = false
    settingsMessage.value = { tone: 'error', text: errorMessage(e, '저장하지 못했습니다.') }
  } finally {
    saving.value = false
  }
}

// ---------------------------------------------------------------- 공지
const noticePage = ref(1)
const notices = useLoader(() => adminApi.notices(noticePage.value), { immediate: false })
watch(noticePage, () => notices.reload())
const noticeForm = reactive({ open: false, id: null as number | null, title: '', body: '', status: 'DRAFT', startAt: '', endAt: '', saving: false, error: '' })

function openNotice(n?: Notice) {
  Object.assign(noticeForm, { open: true, id: n?.noticeId ?? null, title: n?.title ?? '', body: n?.body ?? '', status: n?.status ?? 'DRAFT',
    startAt: toDateTimeInput(n?.startAt), endAt: toDateTimeInput(n?.endAt), error: '' })
}

async function saveNotice(status?: string) {
  noticeForm.error = ''
  if (!noticeForm.title.trim() || !noticeForm.body.trim()) {
    noticeForm.error = '제목과 내용을 입력하세요.'
    return
  }
  noticeForm.saving = true
  const body = { title: noticeForm.title.trim(), body: noticeForm.body, status: status ?? noticeForm.status,
    startAt: fromDateTimeInput(noticeForm.startAt), endAt: fromDateTimeInput(noticeForm.endAt) }
  try {
    if (noticeForm.id) await adminApi.updateNotice(noticeForm.id, body)
    else await adminApi.createNotice(body)
    noticeForm.open = false
    await notices.reload()
    await app.loadStatus(true)
  } catch (e) {
    noticeForm.error = errorMessage(e, '저장하지 못했습니다.')
  } finally {
    noticeForm.saving = false
  }
}

async function setNoticeStatus(n: Notice, status: string) {
  await adminApi.updateNotice(n.noticeId, { status, startAt: n.startAt, endAt: n.endAt })
  await notices.reload()
  await app.loadStatus(true)
}

const NOTICE_TONE: Record<string, 'neutral' | 'success' | 'warning'> = { DRAFT: 'neutral', PUBLISHED: 'success', ENDED: 'warning' }
const noticeColumns: DataTableColumn[] = [
  { key: 'title', label: '제목' }, { key: 'status', label: '상태', align: 'center' }, { key: 'period', label: '게시 기간' },
  { key: 'actions', label: '', align: 'right' },
]

// ---------------------------------------------------------------- 이력·감사 로그
const historyPage = ref(1)
const history = useLoader(() => adminApi.settingHistory(historyPage.value), { immediate: false })
watch(historyPage, () => history.reload())

const auditPage = ref(1)
const auditFilter = reactive({ targetType: '', from: '', to: '' })
const audits = useLoader(() => adminApi.auditLogs({ ...auditFilter, page: auditPage.value }), { immediate: false })
watch(auditPage, () => audits.reload())
const auditDetail = ref<AuditLog | null>(null)

watch(tab, (t) => {
  if (t === 'notices' && !notices.data.value) notices.load()
  if (t === 'history' && !history.data.value) history.load()
  if (t === 'audit' && !audits.data.value) audits.load()
})
onMounted(() => app.loadCodes())

const TARGET_TYPES = ['', 'USER', 'CONTENT_PACKAGE', 'SCHEDULE_DAY', 'SERVICE_SETTING', 'NOTICE', 'HOLIDAY', 'COMMON_CODE', 'MENU', 'ROLE_MENU_PERMISSION']
const auditColumns: DataTableColumn[] = [
  { key: 'createdAt', label: '일시', width: '150px' }, { key: 'actorName', label: '작업자' }, { key: 'action', label: '동작' },
  { key: 'target', label: '대상' }, { key: 'ip', label: 'IP' },
]
const historyColumns: DataTableColumn[] = [
  { key: 'changedAt', label: '일시', width: '150px' }, { key: 'settingKey', label: '설정' }, { key: 'change', label: '변경' },
  { key: 'changedByName', label: '작업자' },
]
</script>

<template>
  <div class="flex flex-col gap-5">
    <PageHeader title="서비스 설정" description="점검 모드, 가입 허용, 콘텐츠 필수 구성 기준과 공지를 관리합니다. 모든 변경은 감사 로그에 남습니다." />
    <TabBar v-model="tab" label="서비스 설정" :tabs="[
      { key: 'settings', label: '설정' }, { key: 'notices', label: '공지' }, { key: 'history', label: '설정 변경 이력' }, { key: 'audit', label: '감사 로그' },
    ]" />

    <section v-if="tab === 'settings'" class="flex max-w-3xl flex-col gap-4 rounded-card border border-line bg-surface p-5">
      <AlertBox v-if="settings.error.value" tone="error">{{ settings.error.value }}</AlertBox>
      <div v-for="s in settings.data.value ?? []" :key="s.settingKey" class="grid items-center gap-2 border-b border-line pb-3 md:grid-cols-[240px_1fr]">
        <div>
          <p class="font-medium text-ink">{{ LABELS[s.settingKey] ?? s.settingKey }}</p>
          <p class="text-[13px] text-muted">{{ s.description }}</p>
        </div>
        <SelectField v-if="s.settingKey === 'MAINTENANCE_MODE' || s.settingKey === 'SIGNUP_ENABLED'" :id="`st-${s.settingKey}`"
          v-model="values[s.settingKey]" :label="LABELS[s.settingKey] ?? s.settingKey" compact
          :options="[{ value: 'true', label: '켜기' }, { value: 'false', label: '끄기' }]" />
        <FormField v-else :id="`st-${s.settingKey}`" v-model="values[s.settingKey]" :label="LABELS[s.settingKey] ?? s.settingKey"
          :type="s.settingKey.startsWith('MIN_') ? 'number' : 'text'" />
      </div>
      <AlertBox v-if="settingsMessage" :tone="settingsMessage.tone">{{ settingsMessage.text }}</AlertBox>
      <div class="flex items-center gap-3">
        <BaseButton :loading="saving" :disabled="!changed.length" @click="requestSave">변경 저장</BaseButton>
        <span v-if="changed.length" class="text-sm text-muted">{{ changed.length }}개 변경</span>
      </div>
    </section>

    <template v-else-if="tab === 'notices'">
      <DataTable :columns="noticeColumns" :rows="notices.data.value?.items ?? []" row-key="noticeId" :loading="notices.loading.value"
        :error="notices.error.value" empty-title="공지가 없습니다" @retry="notices.reload">
        <template #actions><BaseButton @click="openNotice()">공지 작성</BaseButton></template>
        <template #cell-title="{ row }"><button type="button" class="text-left font-medium text-primary" @click="openNotice(row)">{{ row.title }}</button></template>
        <template #cell-status="{ row }"><StatusBadge :tone="NOTICE_TONE[row.status]">{{ app.label('NOTICE_STATUS', row.status) }}</StatusBadge></template>
        <template #cell-period="{ row }">{{ row.startAt ? formatDateTime(row.startAt) : '즉시' }} ~ {{ row.endAt ? formatDateTime(row.endAt) : '종료 시까지' }}</template>
        <template #cell-actions="{ row }">
          <button v-if="row.status !== 'PUBLISHED'" type="button" class="text-sm text-primary" @click="setNoticeStatus(row, 'PUBLISHED')">게시</button>
          <button v-else type="button" class="text-sm text-danger" @click="setNoticeStatus(row, 'ENDED')">종료</button>
        </template>
        <template #footer><PaginationBar v-model:page="noticePage" :total-pages="notices.data.value?.totalPages ?? 0" /></template>
      </DataTable>
    </template>

    <DataTable v-else-if="tab === 'history'" :columns="historyColumns" :rows="history.data.value?.items ?? []" row-key="historyId"
      :loading="history.loading.value" :error="history.error.value" empty-title="변경 이력이 없습니다" @retry="history.reload">
      <template #cell-changedAt="{ row }">{{ formatDateTime(row.changedAt) }}</template>
      <template #cell-settingKey="{ row }">{{ LABELS[row.settingKey] ?? row.settingKey }}</template>
      <template #cell-change="{ row }">{{ row.beforeValue ?? '-' }} → <strong class="text-ink">{{ row.afterValue }}</strong></template>
      <template #footer><PaginationBar v-model:page="historyPage" :total-pages="history.data.value?.totalPages ?? 0" /></template>
    </DataTable>

    <DataTable v-else :columns="auditColumns" :rows="audits.data.value?.items ?? []" row-key="logId" clickable
      :loading="audits.loading.value" :error="audits.error.value" empty-title="감사 로그가 없습니다"
      :caption="audits.data.value ? `${audits.data.value.totalCount}건 · 행을 누르면 변경 전후를 봅니다` : undefined"
      @row-click="(r) => (auditDetail = r)" @retry="audits.reload">
      <template #filters>
        <form class="flex flex-wrap items-end gap-2" @submit.prevent="auditPage = 1; audits.reload()">
          <SelectField id="au-type" v-model="auditFilter.targetType" label="대상 유형" compact :options="TARGET_TYPES.map((t) => ({ value: t, label: t || '전체' }))" />
          <div class="w-40"><FormField id="au-from" v-model="auditFilter.from" label="시작일" type="date" /></div>
          <div class="w-40"><FormField id="au-to" v-model="auditFilter.to" label="종료일" type="date" /></div>
          <BaseButton type="submit" variant="secondary">조회</BaseButton>
        </form>
      </template>
      <template #cell-createdAt="{ row }">{{ formatDateTime(row.createdAt) }}</template>
      <template #cell-target="{ row }">{{ row.targetType }}{{ row.targetId ? ` #${row.targetId}` : '' }}</template>
      <template #footer><PaginationBar v-model:page="auditPage" :total-pages="audits.data.value?.totalPages ?? 0" /></template>
    </DataTable>

    <BaseModal v-model:open="noticeForm.open" :title="noticeForm.id ? '공지 수정' : '공지 작성'" width="md">
      <form id="notice-form" class="flex flex-col gap-4" novalidate @submit.prevent="saveNotice()">
        <FormField id="nt-title" v-model="noticeForm.title" label="제목" required :maxlength="200" />
        <TextAreaField id="nt-body" v-model="noticeForm.body" label="내용" required :rows="5" />
        <div class="grid grid-cols-2 gap-3">
          <FormField id="nt-start" v-model="noticeForm.startAt" label="게시 시작(비우면 즉시)" type="datetime-local" />
          <FormField id="nt-end" v-model="noticeForm.endAt" label="게시 종료(비우면 종료 시까지)" type="datetime-local" />
        </div>
        <SelectField id="nt-status" v-model="noticeForm.status" label="상태"
          :options="[{ value: 'DRAFT', label: '작성 중' }, { value: 'PUBLISHED', label: '게시' }, { value: 'ENDED', label: '종료' }]" />
        <AlertBox v-if="noticeForm.error" tone="error">{{ noticeForm.error }}</AlertBox>
      </form>
      <template #actions>
        <BaseButton variant="secondary" block @click="noticeForm.open = false">취소</BaseButton>
        <BaseButton type="submit" form="notice-form" block :loading="noticeForm.saving">저장</BaseButton>
      </template>
    </BaseModal>

    <BaseModal :open="!!auditDetail" title="감사 로그 상세" width="md" @update:open="(v) => { if (!v) auditDetail = null }">
      <dl v-if="auditDetail" class="grid grid-cols-[90px_1fr] gap-x-3 gap-y-2 text-sm">
        <dt class="text-muted">일시</dt><dd>{{ formatDateTime(auditDetail.createdAt) }}</dd>
        <dt class="text-muted">작업자</dt><dd>{{ auditDetail.actorName }} (#{{ auditDetail.actorId }})</dd>
        <dt class="text-muted">동작</dt><dd>{{ auditDetail.action }}</dd>
        <dt class="text-muted">대상</dt><dd>{{ auditDetail.targetType }} {{ auditDetail.targetId ?? '' }}</dd>
        <dt class="text-muted">변경 전</dt><dd><pre class="overflow-x-auto rounded-control bg-subtle p-2 text-xs whitespace-pre-wrap">{{ auditDetail.beforeJson ?? '-' }}</pre></dd>
        <dt class="text-muted">변경 후</dt><dd><pre class="overflow-x-auto rounded-control bg-subtle p-2 text-xs whitespace-pre-wrap">{{ auditDetail.afterJson ?? '-' }}</pre></dd>
      </dl>
      <template #actions><BaseButton variant="secondary" block @click="auditDetail = null">닫기</BaseButton></template>
    </BaseModal>

    <ConfirmDialog v-model:open="maintenanceConfirm" title="점검 모드를 켤까요?" tone="danger" confirm-label="점검 모드 켜기" :loading="saving" @confirm="saveSettings">
      학생·학부모는 바로 점검 화면을 보고 학습할 수 없습니다. 관리자 화면은 그대로 쓸 수 있어요.
    </ConfirmDialog>
  </div>
</template>
