<script setup lang="ts">
/**
 * AD-12 사용자 관리: 이름·이메일 검색, 역할·상태 필터, 상세(연결 관계·수강 과목), 활성·정지, 역할 변경,
 * 비밀번호 초기화 메일. 성적은 표시하지 않는다.
 */
import { reactive, ref, watch } from 'vue'
import { useSessionStore } from '@shared/auth/session'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import BaseModal from '@shared/components/BaseModal.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import DataTable, { type DataTableColumn } from '@shared/components/DataTable.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import PaginationBar from '@shared/components/PaginationBar.vue'
import SelectField from '@shared/components/SelectField.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { formatDate, formatDateTime } from '@shared/utils/format'
import { adminApi, type UserDetail } from '@/api'

const app = useAppStore()
const session = useSessionStore()
const filter = reactive({ keyword: '', role: '', status: '' })
const page = ref(1)
const { data, loading, error, reload } = useLoader(() => adminApi.users({ ...filter, page: page.value }))
watch(page, reload)
watch(() => [filter.role, filter.status], () => {
  page.value = 1
  reload()
})

const detail = ref<UserDetail | null>(null)
const detailError = ref('')
const acting = ref(false)
const actionMessage = ref<{ tone: 'success' | 'error'; text: string } | null>(null)
const confirm = ref<null | { kind: 'status' | 'role' | 'reset'; value?: string }>(null)
const newRole = ref('')

async function openDetail(userId: number) {
  detailError.value = ''
  actionMessage.value = null
  try {
    detail.value = await adminApi.user(userId)
    newRole.value = detail.value.role
  } catch (e) {
    detailError.value = errorMessage(e)
  }
}

async function runAction() {
  if (!detail.value || !confirm.value) return
  acting.value = true
  actionMessage.value = null
  const id = detail.value.userId
  try {
    if (confirm.value.kind === 'status') {
      detail.value = await adminApi.userStatus(id, confirm.value.value!)
      actionMessage.value = { tone: 'success', text: confirm.value.value === 'SUSPENDED' ? '정지했습니다. 기존 로그인도 바로 끊겼습니다.' : '활성화했습니다.' }
    } else if (confirm.value.kind === 'role') {
      detail.value = await adminApi.userRole(id, newRole.value)
      actionMessage.value = { tone: 'success', text: '역할을 바꿨습니다. 그 사용자는 다시 로그인해야 합니다.' }
    } else {
      const res = await adminApi.resetPassword(id)
      actionMessage.value = res.mailSent
        ? { tone: 'success', text: '비밀번호를 초기화하고 재설정 안내 메일을 보냈습니다.' }
        : { tone: 'error', text: '비밀번호는 초기화했지만 메일을 보내지 못했습니다. 메일 설정을 확인하세요.' }
    }
    await reload()
  } catch (e) {
    actionMessage.value = { tone: 'error', text: errorMessage(e) }
  } finally {
    acting.value = false
    confirm.value = null
  }
}

const STATUS_TONE: Record<string, 'success' | 'warning' | 'danger' | 'neutral'> = { ACTIVE: 'success', CONSENT_PENDING: 'warning', SUSPENDED: 'danger', WITHDRAWN: 'neutral' }
const columns: DataTableColumn[] = [
  { key: 'name', label: '이름' }, { key: 'email', label: '이메일' }, { key: 'role', label: '역할', align: 'center' },
  { key: 'status', label: '상태', align: 'center' }, { key: 'school', label: '학교·학년' }, { key: 'createdAt', label: '가입일', width: '110px' },
  { key: 'lastLoginAt', label: '최근 로그인', width: '150px' },
]
const CONFIRM_TEXT = {
  status: (v?: string) => (v === 'SUSPENDED' ? '정지하면 이 사용자의 모든 로그인이 바로 끊기고 다시 로그인할 수 없습니다.' : '이 계정을 다시 사용할 수 있게 합니다.'),
  role: () => '역할을 바꾸면 그 사용자의 로그인이 끊기고, 다시 로그인하면 새 역할의 화면을 봅니다.',
  reset: () => '기존 비밀번호를 쓸 수 없게 하고, 비밀번호 찾기로 새 비밀번호를 정하라는 메일을 보냅니다.',
}
</script>

<template>
  <div class="flex flex-col gap-5">
    <PageHeader title="사용자 관리" description="계정 상태와 역할, 학생-보호자 연결을 확인합니다. 학생 성적은 이 화면에 표시하지 않습니다." />

    <DataTable :columns="columns" :rows="data?.items ?? []" row-key="userId" clickable :loading="loading" :error="error"
      :caption="data ? `${data.totalCount}명` : undefined" empty-title="조건에 맞는 사용자가 없습니다"
      @row-click="(r) => openDetail(r.userId)" @retry="reload">
      <template #filters>
        <form class="flex flex-wrap items-end gap-2" @submit.prevent="page = 1; reload()">
          <label class="flex flex-col gap-1 text-xs text-muted">이름·이메일
            <input v-model="filter.keyword" class="h-10 w-56 rounded-control border border-line-strong bg-surface px-2.5 text-sm text-ink" />
          </label>
          <SelectField id="us-role" v-model="filter.role" label="역할" compact :options="[{ value: '', label: '전체' }, ...['STUDENT', 'PARENT', 'ADMIN'].map((r) => ({ value: r, label: app.label('USER_ROLE', r) }))]" />
          <SelectField id="us-status" v-model="filter.status" label="상태" compact :options="[{ value: '', label: '전체' }, ...['ACTIVE', 'CONSENT_PENDING', 'SUSPENDED', 'WITHDRAWN'].map((s) => ({ value: s, label: app.label('ACCOUNT_STATUS', s) }))]" />
          <BaseButton type="submit" variant="secondary">검색</BaseButton>
        </form>
      </template>
      <template #cell-name="{ row }"><span class="font-medium text-ink">{{ row.name }}</span></template>
      <template #cell-role="{ row }">{{ app.label('USER_ROLE', row.role) }}</template>
      <template #cell-status="{ row }"><StatusBadge :tone="STATUS_TONE[row.status]">{{ app.label('ACCOUNT_STATUS', row.status) }}</StatusBadge></template>
      <template #cell-school="{ row }">{{ row.schoolName ? `${row.schoolName} ${app.label('GRADE', row.grade)}` : '-' }}</template>
      <template #cell-createdAt="{ row }">{{ formatDate(row.createdAt) }}</template>
      <template #cell-lastLoginAt="{ row }">{{ formatDateTime(row.lastLoginAt) }}</template>
      <template #footer><PaginationBar v-model:page="page" :total-pages="data?.totalPages ?? 0" /></template>
    </DataTable>
    <AlertBox v-if="detailError" tone="error">{{ detailError }}</AlertBox>

    <BaseModal :open="!!detail" :title="detail ? `${detail.name} 님` : ''" width="md" @update:open="(v) => { if (!v) detail = null }">
      <div v-if="detail" class="flex max-h-[65vh] flex-col gap-4 overflow-y-auto pr-1">
        <dl class="grid grid-cols-[90px_1fr] gap-x-3 gap-y-2 text-sm">
          <dt class="text-muted">이메일</dt><dd>{{ detail.email }}</dd>
          <dt class="text-muted">연락처</dt><dd>{{ detail.phone ?? '-' }}</dd>
          <dt class="text-muted">역할</dt><dd>{{ app.label('USER_ROLE', detail.role) }}</dd>
          <dt class="text-muted">상태</dt><dd><StatusBadge :tone="STATUS_TONE[detail.status]">{{ app.label('ACCOUNT_STATUS', detail.status) }}</StatusBadge></dd>
          <dt class="text-muted">가입일</dt><dd>{{ formatDateTime(detail.createdAt) }}</dd>
          <template v-if="detail.studentProfile">
            <dt class="text-muted">학교</dt><dd>{{ detail.studentProfile.schoolName }} · {{ app.label('GRADE', detail.studentProfile.grade) }}</dd>
            <dt class="text-muted">수강 과목</dt>
            <dd>{{ detail.courses.length ? detail.courses.map((c) => `${c.subjectName}(${c.textbookName ?? '공통'})`).join(', ') : '없음' }}</dd>
          </template>
          <dt class="text-muted">연결</dt>
          <dd>
            <span v-if="!detail.links.length">없음</span>
            <ul v-else class="flex flex-col gap-1">
              <li v-for="l in detail.links" :key="l.linkId">
                학생 {{ l.studentName }} ↔ 보호자 {{ l.parentName }} <StatusBadge :tone="l.status === 'LINKED' ? 'success' : 'warning'">{{ app.label('LINK_STATUS', l.status) }}</StatusBadge>
              </li>
            </ul>
          </dd>
        </dl>

        <div v-if="detail.userId !== session.user?.userId" class="flex flex-col gap-3 border-t border-line pt-4">
          <div class="flex flex-wrap gap-2">
            <BaseButton v-if="detail.status === 'ACTIVE'" variant="danger" @click="confirm = { kind: 'status', value: 'SUSPENDED' }">계정 정지</BaseButton>
            <BaseButton v-if="detail.status === 'SUSPENDED'" @click="confirm = { kind: 'status', value: 'ACTIVE' }">정지 해제</BaseButton>
            <BaseButton variant="secondary" @click="confirm = { kind: 'reset' }">비밀번호 초기화 메일</BaseButton>
          </div>
          <div class="flex flex-wrap items-end gap-2">
            <SelectField id="us-newrole" v-model="newRole" label="역할 변경" compact :options="['STUDENT', 'PARENT', 'ADMIN'].map((r) => ({ value: r, label: app.label('USER_ROLE', r) }))" />
            <BaseButton variant="secondary" :disabled="newRole === detail.role" @click="confirm = { kind: 'role' }">역할 변경</BaseButton>
          </div>
        </div>
        <p v-else class="text-sm text-muted">자기 계정의 상태와 역할은 바꿀 수 없습니다.</p>
        <AlertBox v-if="actionMessage" :tone="actionMessage.tone">{{ actionMessage.text }}</AlertBox>
      </div>
      <template #actions><BaseButton variant="secondary" block @click="detail = null">닫기</BaseButton></template>
    </BaseModal>

    <ConfirmDialog :open="!!confirm" title="계속할까요?" :tone="confirm?.kind === 'status' && confirm.value === 'SUSPENDED' ? 'danger' : 'primary'"
      confirm-label="확인" :loading="acting" @update:open="(v) => { if (!v) confirm = null }" @confirm="runAction">
      {{ confirm ? CONFIRM_TEXT[confirm.kind](confirm.value) : '' }}
    </ConfirmDialog>
  </div>
</template>
