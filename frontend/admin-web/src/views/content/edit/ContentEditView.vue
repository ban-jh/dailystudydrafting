<script setup lang="ts">
/**
 * AD-03 콘텐츠 편집: 챕터 하나의 콘텐츠 묶음(버전)을 탭으로 편집한다(학습자료·문제·AI 생성·검수).
 * 상단에 버전·검수 상태·누락 항목을 항상 보여준다. 승인된 버전은 새 버전을 만들어 고친다.
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import LoadState from '@shared/components/LoadState.vue'
import StateMessage from '@shared/components/StateMessage.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import TabBar from '@shared/components/TabBar.vue'
import { errorMessage } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { REVIEW_TONE, adminApi, type Chapter, type PackageDetail, type PackageSummary } from '@/api'
import AiTab from './AiTab.vue'
import MaterialsTab from './MaterialsTab.vue'
import QuestionsTab from './QuestionsTab.vue'
import ReviewTab from './ReviewTab.vue'

type Tab = 'materials' | 'questions' | 'ai' | 'review'

const app = useAppStore()
const route = useRoute()
const router = useRouter()
const chapterId = Number(route.params.chapterId)

const tab = ref<Tab>((['materials', 'questions', 'ai', 'review'] as Tab[]).includes(route.query.tab as Tab) ? (route.query.tab as Tab) : 'materials')
const packages = ref<PackageSummary[]>([])
const packageId = ref<number | null>(route.query.package ? Number(route.query.package) : null)
const detail = ref<PackageDetail | null>(null)
const chapter = ref<Chapter | null>(null)
const loading = ref(true)
const error = ref<string | null>(null)
const creating = ref(false)
const createError = ref('')
const createConfirm = ref(false)

async function loadPackages() {
  packages.value = await adminApi.packages(chapterId)
  if (!packages.value.some((p) => p.packageId === packageId.value)) {
    packageId.value = packages.value[0]?.packageId ?? null
  }
}

async function loadDetail() {
  if (!packageId.value) {
    detail.value = null
    return
  }
  detail.value = await adminApi.packageDetail(packageId.value)
  chapter.value = detail.value.chapter
}

async function loadAll() {
  loading.value = true
  error.value = null
  try {
    const [ch] = await Promise.all([adminApi.chapter(chapterId), loadPackages()])
    chapter.value = ch
    await loadDetail()
  } catch (e) {
    error.value = errorMessage(e, '불러오지 못했습니다.')
  } finally {
    loading.value = false
  }
}

/** 탭에서 내용이 바뀌면 상세(누락 항목 포함)와 버전 목록을 다시 받는다. */
async function refresh() {
  await Promise.all([loadPackages(), loadDetail()])
}

watch(packageId, (id) => {
  router.replace({ query: { ...route.query, package: id ? String(id) : undefined } })
  loadDetail().catch((e) => (error.value = errorMessage(e)))
})
watch(tab, (t) => router.replace({ query: { ...route.query, tab: t } }))

const info = computed(() => detail.value?.packageInfo ?? null)
const hasOpenVersion = computed(() => packages.value.some((p) => ['DRAFT', 'REJECTED', 'REVIEW_PENDING'].includes(p.reviewStatus)))

async function createVersion() {
  creating.value = true
  createError.value = ''
  try {
    const created = await adminApi.createPackage(chapterId, info.value?.packageId ?? null)
    createConfirm.value = false
    await loadPackages()
    packageId.value = created.packageInfo.packageId
    tab.value = 'materials'
  } catch (e) {
    createConfirm.value = false
    createError.value = errorMessage(e, '새 버전을 만들지 못했습니다.')
  } finally {
    creating.value = false
  }
}

function selectPackage(id: number) {
  packageId.value = id
}

onMounted(loadAll)
</script>

<template>
  <div class="flex flex-col gap-5">
    <RouterLink to="/admin/contents" class="text-sm text-primary">← 학습 정보 목록</RouterLink>

    <LoadState :loading="loading" :error="error" :ready="!loading" @retry="loadAll">
      <header class="flex flex-col gap-3 rounded-card border border-line bg-surface px-5 py-4">
        <div class="flex flex-wrap items-start justify-between gap-3">
          <div class="min-w-0">
            <p v-if="chapter" class="text-sm text-muted">
              {{ app.label('GRADE', chapter.grade) }} {{ chapter.subjectName }} · {{ chapter.textbookName ?? '공통' }}
            </p>
            <h1 class="text-[24px] font-bold text-ink">{{ chapter?.title ?? `챕터 ${chapterId}` }}</h1>
          </div>
          <div class="flex flex-wrap items-center gap-2">
            <label v-if="packages.length" class="flex items-center gap-2 text-sm text-muted">버전
              <select :value="packageId ?? ''" class="h-10 rounded-control border border-line-strong bg-surface px-2.5 text-sm text-ink"
                @change="selectPackage(Number(($event.target as HTMLSelectElement).value))">
                <option v-for="p in packages" :key="p.packageId" :value="p.packageId">
                  v{{ p.version }} · {{ app.label('REVIEW_STATUS', p.reviewStatus) }}{{ p.isCurrentApproved ? ' · 제공 중' : '' }}{{ p.sourceType === 'AI' ? ' · AI' : '' }}
                </option>
              </select>
            </label>
            <BaseButton variant="secondary" :disabled="hasOpenVersion" @click="createConfirm = true">새 버전 만들기</BaseButton>
          </div>
        </div>

        <div v-if="info" class="flex flex-wrap items-center gap-2">
          <StatusBadge :tone="REVIEW_TONE[info.reviewStatus]">{{ app.label('REVIEW_STATUS', info.reviewStatus) }}</StatusBadge>
          <StatusBadge :tone="info.completeness === 'COMPLETE' ? 'success' : 'warning'">{{ info.completeness === 'COMPLETE' ? '필수 구성 완료' : '누락 있음' }}</StatusBadge>
          <StatusBadge v-if="info.isCurrentApproved" tone="primary">학생에게 제공 중</StatusBadge>
          <StatusBadge v-if="info.schedulable" tone="success">스케줄 가능</StatusBadge>
          <span v-if="!info.editable" class="text-sm text-muted">이 버전은 수정할 수 없습니다. 고치려면 새 버전을 만드세요.</span>
        </div>
        <ul v-if="info?.missingItems.length" class="flex flex-col gap-1 rounded-control bg-warning-soft px-4 py-3 text-sm text-warning">
          <li v-for="m in info.missingItems" :key="m">· {{ m }}</li>
        </ul>
        <p v-if="hasOpenVersion" class="text-[13px] text-muted">작성·검수 중인 버전이 있으면 새 버전을 만들 수 없습니다.</p>
        <AlertBox v-if="createError" tone="error">{{ createError }}</AlertBox>
      </header>

      <TabBar v-model="tab" label="콘텐츠 편집" :tabs="[
        { key: 'materials', label: '학습자료', badge: detail?.materials.length ?? '' },
        { key: 'questions', label: '문제', badge: detail?.questions.length ?? '' },
        { key: 'ai', label: 'AI 생성' },
        { key: 'review', label: '검수' },
      ]" />

      <AiTab v-if="tab === 'ai'" :chapter-id="chapterId" :has-open-version="hasOpenVersion" @open-package="(id) => { packageId = id; tab = 'materials'; refresh() }" />
      <StateMessage v-else-if="!detail" title="아직 콘텐츠가 없습니다" description="새 버전을 만들어 직접 작성하거나, AI 생성 탭에서 초안을 만드세요.">
        <BaseButton :loading="creating" @click="createVersion">새 버전 만들기</BaseButton>
        <BaseButton variant="secondary" @click="tab = 'ai'">AI로 초안 만들기</BaseButton>
      </StateMessage>
      <MaterialsTab v-else-if="tab === 'materials'" :detail="detail" @changed="refresh" />
      <QuestionsTab v-else-if="tab === 'questions'" :detail="detail" @changed="refresh" />
      <ReviewTab v-else :detail="detail" @changed="refresh" />
    </LoadState>

    <ConfirmDialog v-model:open="createConfirm" title="새 버전을 만들까요?" confirm-label="만들기" :loading="creating" @confirm="createVersion">
      {{ info ? `현재 보고 있는 v${info.version}의 자료와 문항을 복사해 새 작성 중 버전을 만듭니다.` : '빈 작성 중 버전을 만듭니다.' }}
      새 버전이 승인되기 전까지 학생에게는 지금 제공 중인 버전이 그대로 보입니다.
    </ConfirmDialog>
  </div>
</template>
