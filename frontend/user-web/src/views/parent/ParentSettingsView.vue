<script setup lang="ts">
/**
 * PA-03 자녀 연결·계정 설정: 연결 코드 입력 → 학생 승인 대기 → 연결됨, 연결 해제,
 * 14세 미만 자녀 가입 동의, 보호자 이름·연락처, 비밀번호 변경.
 */
import { onMounted, reactive, ref } from 'vue'
import { useSessionStore } from '@shared/auth/session'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import ChangePasswordForm from '@shared/components/ChangePasswordForm.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import FormField from '@shared/components/FormField.vue'
import LoadState from '@shared/components/LoadState.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { formatDateTime } from '@shared/utils/format'
import { parentApi, type ParentLink } from '@/api'

const session = useSessionStore()
const app = useAppStore()

const links = useLoader(() => parentApi.links())
const code = ref('')
const linking = ref(false)
const linkMessage = ref<{ tone: 'success' | 'error'; text: string } | null>(null)
const unlinkTarget = ref<ParentLink | null>(null)
const consentTarget = ref<ParentLink | null>(null)
const acting = ref(false)

async function requestLink() {
  linkMessage.value = null
  const value = code.value.trim().toUpperCase()
  if (value.length !== 8) {
    linkMessage.value = { tone: 'error', text: '자녀에게 받은 8자리 연결 코드를 입력하세요.' }
    return
  }
  linking.value = true
  try {
    const link = await parentApi.requestLink(value)
    code.value = ''
    linkMessage.value = { tone: 'success', text: `${link.studentName} 학생에게 연결을 요청했습니다. 자녀가 학생 정보에서 승인하면 연결됩니다.` }
    await links.reload()
  } catch (e) {
    linkMessage.value = { tone: 'error', text: errorMessage(e, '연결을 요청하지 못했습니다.') }
  } finally {
    linking.value = false
  }
}

async function unlink() {
  if (!unlinkTarget.value) return
  acting.value = true
  try {
    await parentApi.unlink(unlinkTarget.value.linkId)
    unlinkTarget.value = null
    await links.reload()
  } catch (e) {
    linkMessage.value = { tone: 'error', text: errorMessage(e) }
  } finally {
    acting.value = false
  }
}

async function consent() {
  if (!consentTarget.value) return
  acting.value = true
  try {
    await parentApi.consent(consentTarget.value.linkId)
    linkMessage.value = { tone: 'success', text: `${consentTarget.value.studentName} 학생의 가입에 동의했습니다. 이제 학습을 시작할 수 있어요.` }
    consentTarget.value = null
    await links.reload()
  } catch (e) {
    linkMessage.value = { tone: 'error', text: errorMessage(e) }
  } finally {
    acting.value = false
  }
}

// ---------------------------------------------------------------- 보호자 정보
const profile = reactive({ email: '', name: '', phone: '' })
const profileErrors = reactive({ name: '', phone: '' })
const profileMessage = ref<{ tone: 'success' | 'error'; text: string } | null>(null)
const savingProfile = ref(false)
const PHONE = /^01[016789]-?\d{3,4}-?\d{4}$/

async function saveProfile() {
  profileMessage.value = null
  profileErrors.name = profile.name.trim() ? '' : '이름을 입력하세요.'
  profileErrors.phone = PHONE.test(profile.phone.trim()) ? '' : '휴대전화 번호 형식이 아닙니다.'
  if (profileErrors.name || profileErrors.phone) return
  savingProfile.value = true
  try {
    const saved = await parentApi.updateProfile({ name: profile.name.trim(), phone: profile.phone.trim() })
    if (session.user) session.user.name = saved.name
    profileMessage.value = { tone: 'success', text: '저장했습니다.' }
  } catch (e) {
    profileMessage.value = { tone: 'error', text: errorMessage(e, '저장하지 못했습니다.') }
  } finally {
    savingProfile.value = false
  }
}

onMounted(async () => {
  app.loadCodes()
  try {
    Object.assign(profile, await parentApi.profile())
  } catch {
    // 아래 저장 시 다시 시도
  }
})
</script>

<template>
  <div class="flex flex-col gap-6">
    <PageHeader title="자녀 연결·계정 설정" description="자녀 연결과 보호자 정보를 관리합니다. 자녀는 최대 5명까지 연결할 수 있어요." />

    <section class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5 md:p-7">
      <div class="flex flex-col gap-1">
        <h2 class="text-lg font-bold text-ink">자녀 연결</h2>
        <p class="text-sm text-muted">자녀가 학생 정보에서 발급한 8자리 코드(24시간 유효)를 입력하세요.</p>
      </div>
      <form class="flex flex-wrap items-end gap-3" novalidate @submit.prevent="requestLink">
        <div class="w-56">
          <FormField id="pl-code" v-model="code" label="연결 코드" :maxlength="8" autocomplete="off" placeholder="예) ABCD2345" />
        </div>
        <BaseButton type="submit" :loading="linking">연결 요청</BaseButton>
      </form>
      <AlertBox v-if="linkMessage" :tone="linkMessage.tone">{{ linkMessage.text }}</AlertBox>

      <LoadState :loading="links.loading.value" :error="links.error.value" :ready="!!links.data.value" :rows="1" @retry="links.reload">
        <p v-if="!links.data.value?.length" class="text-[15px] text-muted">연결한 자녀가 없습니다.</p>
        <ul v-else class="flex flex-col divide-y divide-line">
          <li v-for="l in links.data.value" :key="l.linkId" class="flex flex-wrap items-center gap-3 py-3">
            <div class="flex min-w-0 flex-1 flex-col">
              <span class="font-medium text-ink">{{ l.studentName }}</span>
              <span class="text-[13px] text-muted">
                {{ l.status === 'LINKED' ? `연결 ${formatDateTime(l.linkedAt)}` : `요청 ${formatDateTime(l.requestedAt)} · 자녀의 승인을 기다리는 중` }}
              </span>
            </div>
            <StatusBadge :tone="l.status === 'LINKED' ? 'success' : 'warning'">{{ app.label('LINK_STATUS', l.status) }}</StatusBadge>
            <BaseButton v-if="l.consentRequired" @click="consentTarget = l">가입 동의</BaseButton>
            <BaseButton variant="secondary" @click="unlinkTarget = l">{{ l.status === 'LINKED' ? '연결 해제' : '요청 취소' }}</BaseButton>
          </li>
        </ul>
      </LoadState>
    </section>

    <section class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5 md:p-7">
      <h2 class="text-lg font-bold text-ink">보호자 정보</h2>
      <form class="grid max-w-2xl gap-4 md:grid-cols-2" novalidate @submit.prevent="saveProfile">
        <div class="md:col-span-2"><FormField id="pp-email" :model-value="profile.email" label="이메일(로그인 아이디)" disabled /></div>
        <FormField id="pp-name" v-model="profile.name" label="이름" required :error="profileErrors.name" />
        <FormField id="pp-phone" v-model="profile.phone" label="연락처" type="tel" required :error="profileErrors.phone" />
        <div class="flex flex-col gap-3 md:col-span-2">
          <AlertBox v-if="profileMessage" :tone="profileMessage.tone">{{ profileMessage.text }}</AlertBox>
          <div><BaseButton type="submit" :loading="savingProfile">저장</BaseButton></div>
        </div>
      </form>
    </section>

    <section class="flex flex-col gap-4 rounded-card border border-line bg-surface p-5 md:p-7">
      <h2 class="text-lg font-bold text-ink">비밀번호 변경</h2>
      <div class="max-w-md"><ChangePasswordForm /></div>
    </section>

    <ConfirmDialog :open="!!unlinkTarget" :title="unlinkTarget?.status === 'LINKED' ? '연결을 해제할까요?' : '요청을 취소할까요?'"
      confirm-label="확인" tone="danger" :loading="acting" @update:open="(v) => { if (!v) unlinkTarget = null }" @confirm="unlink">
      {{ unlinkTarget?.studentName }} 학생의 학습 결과를 더 이상 볼 수 없습니다.
    </ConfirmDialog>
    <ConfirmDialog :open="!!consentTarget" title="가입에 동의할까요?" confirm-label="동의" :loading="acting"
      @update:open="(v) => { if (!v) consentTarget = null }" @confirm="consent">
      만 14세 미만인 {{ consentTarget?.studentName }} 학생이 Daily Study 에 가입해 이름·이메일·생년월일·학교 정보를 맡기고
      학습하는 것에 보호자로서 동의합니다.
    </ConfirmDialog>
  </div>
</template>
