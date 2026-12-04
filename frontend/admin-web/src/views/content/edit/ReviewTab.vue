<script setup lang="ts">
/**
 * AD-03 검수 탭: 필수 구성 결과, 학생 화면 미리보기, 검수 요청·승인·반려(사유)·사용 중지·재개, 검수 이력.
 * 어떤 버튼이 보일지는 검수 상태로 정하고, 서버가 상태 전이를 다시 검사한다.
 */
import { computed, ref, watch } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import BaseModal from '@shared/components/BaseModal.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import LoadState from '@shared/components/LoadState.vue'
import MarkdownView from '@shared/components/MarkdownView.vue'
import QuestionCard from '@shared/components/QuestionCard.vue'
import TextAreaField from '@shared/components/TextAreaField.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { formatDateTime } from '@shared/utils/format'
import { adminApi, type PackageDetail, type Preview } from '@/api'

const props = defineProps<{ detail: PackageDetail }>()
const emit = defineEmits<{ changed: [] }>()

const app = useAppStore()
const info = computed(() => props.detail.packageInfo)
const reviews = useLoader(() => adminApi.reviews(info.value.packageId))
watch(() => info.value.packageId, () => reviews.reload())
watch(() => info.value.reviewStatus, () => reviews.reload())

const acting = ref(false)
const message = ref<{ tone: 'success' | 'error'; text: string } | null>(null)
const rejectOpen = ref(false)
const rejectComment = ref('')
const confirm = ref<null | 'approve' | 'suspend' | 'resume'>(null)
const preview = ref<Preview | null>(null)
const previewLoading = ref(false)

type Action = 'submit' | 'approve' | 'reject' | 'suspend' | 'resume'
const DONE: Record<Action, string> = {
  submit: '검수를 요청했습니다.', approve: '승인했습니다. 이 버전이 학생에게 제공되고 스케줄에 편성할 수 있습니다.',
  reject: '반려했습니다.', suspend: '사용을 중지했습니다. 학생 화면에서 바로 숨겨집니다.', resume: '사용을 재개했습니다.',
}

async function act(action: Action, comment?: string) {
  acting.value = true
  message.value = null
  try {
    await adminApi.review(info.value.packageId, action, comment)
    message.value = { tone: 'success', text: DONE[action] }
    rejectOpen.value = false
    confirm.value = null
    rejectComment.value = ''
    emit('changed')
  } catch (e) {
    confirm.value = null
    message.value = { tone: 'error', text: errorMessage(e) }
  } finally {
    acting.value = false
  }
}

function reject() {
  if (!rejectComment.value.trim()) {
    message.value = { tone: 'error', text: '반려 사유를 입력하세요.' }
    return
  }
  act('reject', rejectComment.value.trim())
}

async function loadPreview() {
  previewLoading.value = true
  try {
    preview.value = await adminApi.preview(info.value.packageId)
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  } finally {
    previewLoading.value = false
  }
}

const ACTION_LABEL: Record<string, string> = { SUBMIT: '검수 요청', APPROVE: '승인', REJECT: '반려', SUSPEND: '사용 중지', RESUME: '사용 재개' }
</script>

<template>
  <div class="flex flex-col gap-5">
    <section class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
      <h2 class="text-lg font-bold text-ink">필수 구성 검사</h2>
      <AlertBox v-if="info.completeness === 'COMPLETE'" tone="success">필수 구성을 모두 갖췄습니다(학습자료·기초 확인·기본·심화 문항 수, 정답·해설·출처).</AlertBox>
      <ul v-else class="flex flex-col gap-1 rounded-control bg-warning-soft px-4 py-3 text-sm text-warning">
        <li v-for="m in info.missingItems" :key="m">· {{ m }}</li>
      </ul>
    </section>

    <section class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
      <h2 class="text-lg font-bold text-ink">검수 처리</h2>
      <p class="text-sm text-muted">현재 상태: <strong class="text-ink">{{ app.label('REVIEW_STATUS', info.reviewStatus) }}</strong></p>
      <div class="flex flex-wrap gap-2">
        <BaseButton v-if="info.reviewStatus === 'DRAFT' || info.reviewStatus === 'REJECTED'" :loading="acting"
          :disabled="info.completeness !== 'COMPLETE'" @click="act('submit')">검수 요청</BaseButton>
        <template v-if="info.reviewStatus === 'REVIEW_PENDING'">
          <BaseButton :loading="acting" @click="confirm = 'approve'">승인</BaseButton>
          <BaseButton variant="secondary" :disabled="acting" @click="rejectOpen = true">반려</BaseButton>
        </template>
        <BaseButton v-if="info.reviewStatus === 'APPROVED'" variant="danger" :disabled="acting" @click="confirm = 'suspend'">사용 중지</BaseButton>
        <BaseButton v-if="info.reviewStatus === 'SUSPENDED'" :disabled="acting" @click="confirm = 'resume'">사용 재개</BaseButton>
      </div>
      <p v-if="(info.reviewStatus === 'DRAFT' || info.reviewStatus === 'REJECTED') && info.completeness !== 'COMPLETE'" class="text-[13px] text-muted">
        누락 항목을 채우면 검수를 요청할 수 있습니다.
      </p>
      <AlertBox v-if="message" :tone="message.tone">{{ message.text }}</AlertBox>
    </section>

    <section class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
      <div class="flex items-center justify-between gap-2">
        <h2 class="text-lg font-bold text-ink">학생 화면 미리보기</h2>
        <BaseButton variant="secondary" :loading="previewLoading" @click="loadPreview">{{ preview ? '다시 불러오기' : '미리보기' }}</BaseButton>
      </div>
      <div v-if="preview" class="flex flex-col gap-4 rounded-control border border-line bg-canvas p-4">
        <h3 class="text-xl font-bold text-ink">{{ preview.chapter.title }} <span class="text-sm font-normal text-muted">v{{ preview.version }}</span></h3>
        <article v-for="m in preview.materials" :key="m.materialId" class="rounded-card border border-line bg-surface p-4">
          <h4 class="mb-2 font-bold text-ink">{{ m.title }}</h4>
          <MarkdownView :source="m.bodyMd" :attachments="m.attachments" />
          <p class="mt-2 text-[13px] text-muted">출처: {{ m.source }}</p>
        </article>
        <template v-for="[label, list] in ([['기초 확인 문제', preview.checkQuestions], ['기본 문제', preview.basicQuestions], ['심화 문제', preview.advancedQuestions]] as const)" :key="label">
          <h4 class="font-bold text-ink">{{ label }} ({{ list.length }})</h4>
          <div v-for="(q, i) in list" :key="q.questionId" class="rounded-card border border-line bg-surface p-4">
            <QuestionCard :question="q" :number="i + 1" :total="list.length" mode="preview" />
          </div>
        </template>
      </div>
    </section>

    <section class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
      <h2 class="text-lg font-bold text-ink">검수 이력</h2>
      <LoadState :loading="reviews.loading.value" :error="reviews.error.value" :ready="!!reviews.data.value" :rows="1" @retry="reviews.reload">
        <p v-if="!reviews.data.value?.length" class="text-sm text-muted">이력이 없습니다.</p>
        <ol v-else class="flex flex-col divide-y divide-line">
          <li v-for="r in reviews.data.value" :key="r.reviewId" class="flex flex-wrap gap-x-3 gap-y-1 py-2.5 text-sm">
            <span class="w-36 text-muted tabular-nums">{{ formatDateTime(r.reviewedAt) }}</span>
            <strong class="text-ink">{{ ACTION_LABEL[r.action] ?? r.action }}</strong>
            <span class="text-body">{{ r.reviewerName }}</span>
            <span v-if="r.comment" class="w-full text-body md:w-auto">— {{ r.comment }}</span>
          </li>
        </ol>
      </LoadState>
    </section>

    <BaseModal v-model:open="rejectOpen" title="반려 사유">
      <TextAreaField id="rj-comment" v-model="rejectComment" label="사유(필수)" :rows="4" :maxlength="1000"
        placeholder="예) 기본 3번 해설이 정답과 맞지 않습니다." />
      <template #actions>
        <BaseButton variant="secondary" block @click="rejectOpen = false">취소</BaseButton>
        <BaseButton variant="danger" block :loading="acting" @click="reject">반려</BaseButton>
      </template>
    </BaseModal>

    <ConfirmDialog :open="confirm !== null" :tone="confirm === 'suspend' ? 'danger' : 'primary'"
      :title="confirm === 'approve' ? '이 버전을 승인할까요?' : confirm === 'suspend' ? '사용을 중지할까요?' : '사용을 재개할까요?'"
      :confirm-label="confirm === 'approve' ? '승인' : confirm === 'suspend' ? '사용 중지' : '재개'" :loading="acting"
      @update:open="(v) => { if (!v) confirm = null }" @confirm="confirm && act(confirm)">
      <template v-if="confirm === 'approve'">승인하면 이 버전이 학생에게 제공되는 버전이 되고, 이전 승인 버전은 제공을 멈춥니다.</template>
      <template v-else-if="confirm === 'suspend'">학생 화면에서 바로 숨겨집니다. 이미 푼 기록은 그대로 남아요.</template>
      <template v-else>다시 학생에게 제공되고 스케줄에 나타납니다.</template>
    </ConfirmDialog>
  </div>
</template>
