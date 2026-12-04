<script setup lang="ts">
/**
 * ST-07 학생 정보: ① 학교 정보 ② 수강 과목·교과서 ③ 학교 일정(ST-08 이동) ④ 보호자 연결 ⑤ 비밀번호 변경.
 * 동의 대기 학생도 쓸 수 있다.
 */
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { useSessionStore } from '@shared/auth/session'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import ChangePasswordForm from '@shared/components/ChangePasswordForm.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import FormField from '@shared/components/FormField.vue'
import LoadState from '@shared/components/LoadState.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import SelectField from '@shared/components/SelectField.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { formatDateTime } from '@shared/utils/format'
import { maxLength, required, validate } from '@shared/utils/validators'
import { studentApi, type GuardianView } from '@/api'

const route = useRoute()
const session = useSessionStore()
const app = useAppStore()

// ---------------------------------------------------------------- 학교 정보
const profile = useLoader(() => studentApi.profile(), { immediate: false })
const form = reactive({ name: '', schoolName: '', schoolLevel: 'MIDDLE', grade: 'MIDDLE_1' })
const formErrors = reactive<Record<string, string>>({})
const profileMessage = ref<{ tone: 'success' | 'error' | 'warning'; text: string } | null>(null)
const savingProfile = ref(false)
const gradeConfirm = ref(false)

const gradeOptions = computed(() =>
  [1, 2, 3].map((n) => ({ value: `${form.schoolLevel}_${n}`, label: `${form.schoolLevel === 'MIDDLE' ? '중' : '고'}${n}` })))

function fillForm() {
  const p = profile.data.value
  if (p) Object.assign(form, { name: p.name, schoolName: p.schoolName, schoolLevel: p.schoolLevel, grade: p.grade })
}

function requestSaveProfile() {
  formErrors.name = validate(form.name, required('이름'), maxLength(50)) ?? ''
  formErrors.schoolName = validate(form.schoolName, required('학교명'), maxLength(100)) ?? ''
  if (formErrors.name || formErrors.schoolName) return
  if (profile.data.value && form.grade !== profile.data.value.grade) gradeConfirm.value = true
  else saveProfile()
}

async function saveProfile() {
  profileMessage.value = null
  savingProfile.value = true
  try {
    const res = await studentApi.updateProfile({ ...form, name: form.name.trim(), schoolName: form.schoolName.trim() })
    profile.data.value = res.profile
    gradeConfirm.value = false
    if (session.user) session.user.name = res.profile.name
    profileMessage.value = res.courseResetRequired
      ? { tone: 'warning', text: '학년을 바꿨습니다. 아래에서 수강 과목과 교과서를 다시 등록하세요.' }
      : { tone: 'success', text: '저장했습니다.' }
    if (res.courseResetRequired) await loadCourses()
  } catch (e) {
    gradeConfirm.value = false
    profileMessage.value = { tone: 'error', text: errorMessage(e, '저장하지 못했습니다.') }
  } finally {
    savingProfile.value = false
  }
}

// ---------------------------------------------------------------- 수강 과목
const picked = reactive<Record<number, { on: boolean; textbookId: number | null }>>({})
/** 과목 선택지와 내 수강 과목을 함께 받은 뒤 화면에 넘긴다(선택 상태가 빈 채로 그려지지 않게). */
const options = useLoader(async () => {
  const [opts, mine] = await Promise.all([studentApi.courseOptions(), studentApi.courses()])
  for (const key of Object.keys(picked)) delete picked[Number(key)]
  for (const o of opts) {
    const m = mine.find((c) => c.subjectId === o.subjectId)
    picked[o.subjectId] = { on: !!m, textbookId: m?.textbookId ?? null }
  }
  return opts
}, { immediate: false })
const courseMessage = ref<{ tone: 'success' | 'error'; text: string } | null>(null)
const savingCourses = ref(false)

function loadCourses() {
  return options.load()
}

async function saveCourses() {
  courseMessage.value = null
  const list = (options.data.value ?? []).filter((o) => picked[o.subjectId]?.on)
  const missing = list.find((o) => o.textbookRequired && !picked[o.subjectId].textbookId)
  if (missing) {
    courseMessage.value = { tone: 'error', text: `${missing.subjectName}의 교과서를 고르세요.` }
    return
  }
  savingCourses.value = true
  try {
    await studentApi.saveCourses(list.map((o) => ({ subjectId: o.subjectId, textbookId: o.textbookRequired ? picked[o.subjectId].textbookId : null })))
    courseMessage.value = { tone: 'success', text: '수강 과목을 저장했습니다. 오늘의 학습에 바로 반영됩니다.' }
  } catch (e) {
    courseMessage.value = { tone: 'error', text: errorMessage(e, '저장하지 못했습니다.') }
  } finally {
    savingCourses.value = false
  }
}

// ---------------------------------------------------------------- 보호자 연결
const guardians = useLoader(() => studentApi.guardians(), { immediate: false })
const code = ref<{ code: string; expiresAt: string } | null>(null)
const issuing = ref(false)
const guardianMessage = ref('')
const unlinkTarget = ref<GuardianView | null>(null)
const acting = ref(false)

async function issueCode() {
  issuing.value = true
  guardianMessage.value = ''
  try {
    code.value = await studentApi.linkCode()
  } catch (e) {
    guardianMessage.value = errorMessage(e)
  } finally {
    issuing.value = false
  }
}

async function guardianAction(action: () => Promise<GuardianView[]>) {
  acting.value = true
  guardianMessage.value = ''
  try {
    guardians.data.value = await action()
    unlinkTarget.value = null
  } catch (e) {
    guardianMessage.value = errorMessage(e)
  } finally {
    acting.value = false
  }
}

async function copyCode() {
  if (!code.value) return
  try {
    await navigator.clipboard.writeText(code.value.code)
    guardianMessage.value = ''
  } catch {
    // 복사가 막혀 있으면 화면의 코드를 보고 입력한다
  }
}

onMounted(async () => {
  await Promise.all([profile.load(), loadCourses(), guardians.load(), app.loadCodes()])
  fillForm()
  const hash = route.hash.replace('#', '')
  if (hash) {
    await nextTick()
    document.getElementById(hash)?.scrollIntoView({ behavior: 'smooth' })
  }
})
</script>

<template>
  <div class="flex flex-col gap-6">
    <PageHeader title="학생 정보" description="학교 정보와 수강 과목, 보호자 연결을 관리합니다." />

    <AlertBox v-if="session.user?.status === 'CONSENT_PENDING'" tone="warning">
      만 14세 미만이라 보호자 동의 후 학습할 수 있어요. 아래 <strong>보호자 연결</strong>에서 코드를 발급해 보호자에게 전달하세요.
    </AlertBox>

    <!-- ① 학교 정보 -->
    <section id="school" class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5 md:p-7">
      <h2 class="text-lg font-bold text-ink">학교 정보</h2>
      <LoadState :loading="profile.loading.value" :error="profile.error.value" :ready="!!profile.data.value" :rows="2" @retry="profile.reload">
        <form class="grid gap-4 md:grid-cols-2" novalidate @submit.prevent="requestSaveProfile">
          <FormField id="pf-email" :model-value="profile.data.value?.email" label="이메일(로그인 아이디)" disabled />
          <FormField id="pf-birth" :model-value="profile.data.value?.birthDate" label="생년월일" disabled />
          <FormField id="pf-name" v-model="form.name" label="이름" required :error="formErrors.name" />
          <FormField id="pf-school" v-model="form.schoolName" label="학교명" required :error="formErrors.schoolName" />
          <SelectField id="pf-level" v-model="form.schoolLevel" label="학교급" required
            :options="[{ value: 'MIDDLE', label: '중학교' }, { value: 'HIGH', label: '고등학교' }]"
            @change="form.grade = `${form.schoolLevel}_1`" />
          <SelectField id="pf-grade" v-model="form.grade" label="학년" required :options="gradeOptions" />
          <div class="flex flex-col gap-3 md:col-span-2">
            <AlertBox v-if="profileMessage" :tone="profileMessage.tone">{{ profileMessage.text }}</AlertBox>
            <div><BaseButton type="submit" :loading="savingProfile">저장</BaseButton></div>
          </div>
        </form>
      </LoadState>
    </section>

    <!-- ② 수강 과목·교과서 -->
    <section id="courses" class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5 md:p-7">
      <div class="flex flex-col gap-1">
        <h2 class="text-lg font-bold text-ink">수강 과목·교과서</h2>
        <p class="text-sm text-muted">학교에서 쓰는 교과서를 고르면 그 교과서 단원 순서대로 학습이 준비됩니다.</p>
      </div>
      <LoadState :loading="options.loading.value" :error="options.error.value" :ready="!!options.data.value" :rows="2" @retry="loadCourses">
        <p v-if="!options.data.value?.length" class="text-[15px] text-muted">이 학년에 열린 과목이 아직 없습니다.</p>
        <ul v-else class="flex flex-col divide-y divide-line">
          <li v-for="o in options.data.value" :key="o.subjectId" class="flex flex-wrap items-center gap-3 py-3">
            <label class="flex min-w-[140px] items-center gap-2.5 text-[15px] font-medium text-ink">
              <input v-model="picked[o.subjectId].on" type="checkbox" class="size-4 accent-primary" />
              {{ o.subjectName }}
            </label>
            <select v-if="o.textbookRequired" v-model="picked[o.subjectId].textbookId" :disabled="!picked[o.subjectId].on"
              :aria-label="`${o.subjectName} 교과서`"
              class="h-10 min-w-[220px] rounded-control border border-line-strong bg-surface px-3 text-sm disabled:bg-subtle">
              <option :value="null">교과서 선택</option>
              <option v-for="t in o.textbooks" :key="t.textbookId" :value="t.textbookId">{{ t.publisher }} · {{ t.name }}</option>
            </select>
            <span v-else class="text-sm text-muted">교과서 구분 없음(공통)</span>
          </li>
        </ul>
        <AlertBox v-if="courseMessage" :tone="courseMessage.tone">{{ courseMessage.text }}</AlertBox>
        <div><BaseButton :loading="savingCourses" :disabled="!options.data.value?.length" @click="saveCourses">수강 과목 저장</BaseButton></div>
      </LoadState>
    </section>

    <!-- ③ 학교 일정 -->
    <section class="flex flex-wrap items-center justify-between gap-3 rounded-card border border-line bg-surface p-5 md:p-7">
      <div class="flex flex-col gap-1">
        <h2 class="text-lg font-bold text-ink">학교 일정</h2>
        <p class="text-sm text-muted">방학·학교 휴일·시험 일정은 학습 일정에서 등록합니다.</p>
      </div>
      <RouterLink to="/student/calendar" class="inline-flex h-11 items-center rounded-button border border-line-strong bg-surface px-4 text-sm">학습 일정에서 관리</RouterLink>
    </section>

    <!-- ④ 보호자 연결 -->
    <section id="guardians" class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5 md:p-7">
      <div class="flex flex-col gap-1">
        <h2 class="text-lg font-bold text-ink">보호자 연결</h2>
        <p class="text-sm text-muted">연결 코드를 보호자에게 전달하면 보호자가 계정 설정에서 입력합니다. 요청이 오면 여기서 승인하세요. 보호자는 최대 2명입니다.</p>
      </div>
      <div class="flex flex-wrap items-center gap-3">
        <BaseButton variant="secondary" :loading="issuing" @click="issueCode">{{ code ? '코드 다시 발급' : '연결 코드 발급' }}</BaseButton>
        <template v-if="code">
          <button type="button" class="rounded-control bg-primary-soft px-4 py-2 font-mono text-xl font-bold tracking-[0.2em] text-primary-ink select-all"
            :aria-label="`연결 코드 ${code.code}, 눌러서 복사`" @click="copyCode">{{ code.code }}</button>
          <span class="text-sm text-muted">{{ formatDateTime(code.expiresAt) }}까지 유효 · 다시 발급하면 이전 코드는 쓸 수 없어요</span>
        </template>
      </div>
      <LoadState :loading="guardians.loading.value" :error="guardians.error.value" :ready="!!guardians.data.value" :rows="1" @retry="guardians.reload">
        <p v-if="!guardians.data.value?.length" class="text-[15px] text-muted">연결된 보호자가 없습니다.</p>
        <ul v-else class="flex flex-col divide-y divide-line">
          <li v-for="g in guardians.data.value" :key="g.linkId" class="flex flex-wrap items-center gap-3 py-3">
            <div class="flex min-w-0 flex-1 flex-col">
              <span class="font-medium text-ink">{{ g.parentName }} <span class="text-sm font-normal text-muted">{{ g.parentEmail }}</span></span>
              <span class="text-[13px] text-muted">요청 {{ formatDateTime(g.requestedAt) }}</span>
            </div>
            <StatusBadge :tone="g.status === 'LINKED' ? 'success' : 'warning'">{{ app.label('LINK_STATUS', g.status) }}</StatusBadge>
            <template v-if="g.status === 'PENDING'">
              <BaseButton :loading="acting" @click="guardianAction(() => studentApi.approveGuardian(g.linkId))">승인</BaseButton>
              <BaseButton variant="secondary" :disabled="acting" @click="guardianAction(() => studentApi.rejectGuardian(g.linkId))">거절</BaseButton>
            </template>
            <BaseButton v-else variant="secondary" :disabled="acting" @click="unlinkTarget = g">연결 해제</BaseButton>
          </li>
        </ul>
      </LoadState>
      <AlertBox v-if="guardianMessage" tone="error">{{ guardianMessage }}</AlertBox>
    </section>

    <!-- ⑤ 비밀번호 변경 -->
    <section class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5 md:p-7">
      <h2 class="text-lg font-bold text-ink">비밀번호 변경</h2>
      <div class="max-w-md"><ChangePasswordForm /></div>
    </section>

    <ConfirmDialog v-model:open="gradeConfirm" title="학년을 바꿀까요?" confirm-label="학년 변경" :loading="savingProfile" @confirm="saveProfile">
      학년을 바꾸면 수강 과목을 다시 등록해야 하고, 옮겨 둔 이전 학년 학습은 정리됩니다. 풀이 기록은 그대로 남아요.
    </ConfirmDialog>
    <ConfirmDialog :open="!!unlinkTarget" title="보호자 연결을 해제할까요?" confirm-label="연결 해제" tone="danger" :loading="acting"
      @update:open="(v) => { if (!v) unlinkTarget = null }"
      @confirm="unlinkTarget && guardianAction(() => studentApi.unlinkGuardian(unlinkTarget!.linkId))">
      {{ unlinkTarget?.parentName }}님은 더 이상 학습 결과를 볼 수 없습니다.
    </ConfirmDialog>
  </div>
</template>
