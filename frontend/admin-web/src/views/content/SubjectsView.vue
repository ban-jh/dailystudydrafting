<script setup lang="ts">
/**
 * AD-02 과목·교과서·챕터 편집. 삭제 대신 사용 여부(비활성화)로 관리한다(학습 기록 보존).
 * 챕터는 교과서별(또는 공통) 단원 순서를 위·아래 버튼으로 바꾸고 저장한다.
 */
import { computed, reactive, ref, watch } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import BaseModal from '@shared/components/BaseModal.vue'
import FormField from '@shared/components/FormField.vue'
import LoadState from '@shared/components/LoadState.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import SelectField from '@shared/components/SelectField.vue'
import StatusBadge from '@shared/components/StatusBadge.vue'
import TabBar from '@shared/components/TabBar.vue'
import TextAreaField from '@shared/components/TextAreaField.vue'
import { errorMessage, useLoader } from '@shared/composables/useLoader'
import { useAppStore } from '@shared/stores/app'
import { GRADES, adminApi, type Chapter, type Subject, type Textbook } from '@/api'

const app = useAppStore()
const grade = ref('MIDDLE_2')
const includeInactive = ref(false)
const subjects = useLoader(() => adminApi.subjects({ grade: grade.value, includeInactive: includeInactive.value }))
watch([grade, includeInactive], () => subjects.reload())

const selectedId = ref<number | null>(null)
const selected = computed(() => subjects.data.value?.find((s) => s.subjectId === selectedId.value) ?? null)
const textbooks = ref<Textbook[]>([])
const chapters = ref<Chapter[]>([])
const scope = ref<string>('COMMON')
const detailLoading = ref(false)
const orderDirty = ref(false)
const message = ref<{ tone: 'success' | 'error'; text: string } | null>(null)

async function loadDetail() {
  if (!selectedId.value) return
  detailLoading.value = true
  try {
    const [tbs, chs] = await Promise.all([
      adminApi.textbooks(selectedId.value, true),
      adminApi.chapters(selectedId.value, { includeInactive: true }),
    ])
    textbooks.value = tbs
    chapters.value = chs
    if (scope.value !== 'COMMON' && !tbs.some((t) => String(t.textbookId) === scope.value)) scope.value = 'COMMON'
    if (scope.value === 'COMMON' && tbs.length && !chs.some((c) => c.textbookId === null)) scope.value = String(tbs[0].textbookId)
    orderDirty.value = false
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  } finally {
    detailLoading.value = false
  }
}

watch(selectedId, () => {
  message.value = null
  scope.value = 'COMMON'
  loadDetail()
})

const scopeTabs = computed(() => [
  ...textbooks.value.map((t) => ({ key: String(t.textbookId), label: `${t.publisher} ${t.name}`, badge: chapters.value.filter((c) => c.textbookId === t.textbookId).length })),
  { key: 'COMMON', label: '공통', badge: chapters.value.filter((c) => c.textbookId === null).length },
])
const scopeChapters = computed(() => chapters.value
  .filter((c) => (scope.value === 'COMMON' ? c.textbookId === null : String(c.textbookId) === scope.value)))

function moveChapter(index: number, delta: number) {
  const list = scopeChapters.value
  const target = index + delta
  if (target < 0 || target >= list.length) return
  const a = list[index]
  const b = list[target]
  const ia = chapters.value.indexOf(a)
  const ib = chapters.value.indexOf(b)
  const copy = [...chapters.value]
  copy[ia] = b
  copy[ib] = a
  chapters.value = copy
  orderDirty.value = true
}

async function saveOrder() {
  if (!selectedId.value) return
  try {
    await adminApi.reorderChapters(selectedId.value, scope.value === 'COMMON' ? null : Number(scope.value),
      scopeChapters.value.map((c) => c.chapterId))
    message.value = { tone: 'success', text: '단원 순서를 저장했습니다.' }
    await loadDetail()
  } catch (e) {
    message.value = { tone: 'error', text: errorMessage(e) }
  }
}

// ---------------------------------------------------------------- 편집 창(과목·교과서·챕터 공용)
type EditKind = 'subject' | 'textbook' | 'chapter'
const edit = reactive({
  open: false, kind: 'subject' as EditKind, id: null as number | null, saving: false, error: '',
  name: '', sortOrder: '0', useYn: 'Y', publisher: '', title: '', description: '', curriculumVersion: '', achievementCode: '',
})

function openEdit(kind: EditKind, item?: Subject | Textbook | Chapter) {
  Object.assign(edit, { open: true, kind, id: null, error: '', name: '', sortOrder: '0', useYn: 'Y', publisher: '', title: '',
    description: '', curriculumVersion: '', achievementCode: '' })
  if (kind === 'subject' && item) {
    const s = item as Subject
    Object.assign(edit, { id: s.subjectId, name: s.name, sortOrder: String(s.sortOrder), useYn: s.useYn })
  } else if (kind === 'textbook' && item) {
    const t = item as Textbook
    Object.assign(edit, { id: t.textbookId, name: t.name, publisher: t.publisher, sortOrder: String(t.sortOrder), useYn: t.useYn })
  } else if (kind === 'chapter' && item) {
    const c = item as Chapter
    Object.assign(edit, { id: c.chapterId, title: c.title, description: c.description ?? '', useYn: c.useYn,
      curriculumVersion: c.curriculumVersion ?? '', achievementCode: c.achievementCode ?? '' })
  }
}

const editTitle = computed(() => `${edit.kind === 'subject' ? '과목' : edit.kind === 'textbook' ? '교과서' : '챕터'} ${edit.id ? '수정' : '등록'}`)

async function saveEdit() {
  edit.error = ''
  edit.saving = true
  try {
    if (edit.kind === 'subject') {
      const body = { name: edit.name.trim(), schoolLevel: grade.value.split('_')[0], grade: grade.value, sortOrder: Number(edit.sortOrder) || 0, useYn: edit.useYn }
      const saved = edit.id ? await adminApi.updateSubject(edit.id, body) : await adminApi.createSubject(body)
      await subjects.reload()
      selectedId.value = saved.subjectId
    } else if (edit.kind === 'textbook' && selectedId.value) {
      const body = { publisher: edit.publisher.trim(), name: edit.name.trim(), sortOrder: Number(edit.sortOrder) || 0, useYn: edit.useYn }
      if (edit.id) await adminApi.updateTextbook(edit.id, body)
      else {
        const t = await adminApi.createTextbook(selectedId.value, body)
        scope.value = String(t.textbookId)
      }
      await loadDetail()
    } else if (edit.kind === 'chapter' && selectedId.value) {
      const body = { title: edit.title.trim(), description: edit.description.trim() || null, useYn: edit.useYn,
        curriculumVersion: edit.curriculumVersion.trim() || null, achievementCode: edit.achievementCode.trim() || null,
        textbookId: scope.value === 'COMMON' ? null : Number(scope.value) }
      if (edit.id) await adminApi.updateChapter(edit.id, body)
      else await adminApi.createChapter(selectedId.value, body)
      await loadDetail()
    }
    edit.open = false
  } catch (e) {
    edit.error = errorMessage(e, '저장하지 못했습니다.')
  } finally {
    edit.saving = false
  }
}
</script>

<template>
  <div class="flex flex-col gap-5">
    <PageHeader title="과목·교과서·챕터" description="학년별 과목과 교과서, 교과서별 단원 순서를 관리합니다. 학습 기록 보존을 위해 삭제 대신 사용 여부를 바꿉니다." />

    <div class="grid gap-5 xl:grid-cols-[320px_minmax(0,1fr)]">
      <section class="flex flex-col gap-3 rounded-card border border-line bg-surface p-4" aria-label="과목 목록">
        <div class="flex items-end gap-2">
          <SelectField id="sb-grade" v-model="grade" label="학년" compact :options="GRADES" />
          <label class="mb-2 flex items-center gap-1.5 text-sm text-muted"><input v-model="includeInactive" type="checkbox" class="accent-primary" />미사용 포함</label>
        </div>
        <BaseButton variant="secondary" @click="openEdit('subject')">과목 추가</BaseButton>
        <LoadState :loading="subjects.loading.value" :error="subjects.error.value" :ready="!!subjects.data.value" @retry="subjects.reload">
          <p v-if="!subjects.data.value?.length" class="py-4 text-center text-sm text-muted">{{ app.label('GRADE', grade) }} 과목이 없습니다.</p>
          <ul v-else class="flex flex-col gap-1">
            <li v-for="s in subjects.data.value" :key="s.subjectId">
              <button type="button" class="flex w-full items-center justify-between gap-2 rounded-control px-3 py-2.5 text-left"
                :class="selectedId === s.subjectId ? 'bg-primary-soft font-bold text-primary-ink' : 'hover:bg-subtle'"
                :aria-pressed="selectedId === s.subjectId" @click="selectedId = s.subjectId">
                <span>{{ s.name }}</span>
                <span class="flex items-center gap-1.5 text-xs text-muted">
                  교과서 {{ s.textbookCount }} · 챕터 {{ s.chapterCount }}
                  <StatusBadge v-if="s.useYn === 'N'">미사용</StatusBadge>
                </span>
              </button>
            </li>
          </ul>
        </LoadState>
      </section>

      <section v-if="!selected" class="flex items-center justify-center rounded-card border border-dashed border-line-strong bg-surface p-10 text-muted">
        왼쪽에서 과목을 고르세요.
      </section>

      <section v-else class="flex min-w-0 flex-col gap-5">
        <div class="flex flex-wrap items-center justify-between gap-3 rounded-card border border-line bg-surface px-5 py-4">
          <div>
            <p class="text-sm text-muted">{{ app.label('GRADE', selected.grade) }}</p>
            <h2 class="text-xl font-bold text-ink">{{ selected.name }} <StatusBadge v-if="selected.useYn === 'N'">미사용</StatusBadge></h2>
          </div>
          <BaseButton variant="secondary" @click="openEdit('subject', selected)">과목 수정</BaseButton>
        </div>

        <AlertBox v-if="message" :tone="message.tone">{{ message.text }}</AlertBox>

        <div class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
          <div class="flex items-center justify-between gap-2">
            <h3 class="text-lg font-bold text-ink">교과서</h3>
            <BaseButton variant="secondary" @click="openEdit('textbook')">교과서 추가</BaseButton>
          </div>
          <p v-if="!textbooks.length" class="text-sm text-muted">교과서 구분이 없는 과목은 공통 챕터만 등록합니다.</p>
          <ul v-else class="flex flex-wrap gap-2">
            <li v-for="t in textbooks" :key="t.textbookId">
              <button type="button" class="flex items-center gap-2 rounded-full border border-line-strong px-3.5 py-1.5 text-sm hover:bg-subtle"
                @click="openEdit('textbook', t)">
                {{ t.publisher }} · {{ t.name }} <StatusBadge v-if="t.useYn === 'N'">미사용</StatusBadge>
              </button>
            </li>
          </ul>
        </div>

        <div class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <h3 class="text-lg font-bold text-ink">챕터(단원 순서)</h3>
            <div class="flex gap-2">
              <BaseButton v-if="orderDirty" @click="saveOrder">순서 저장</BaseButton>
              <BaseButton variant="secondary" @click="openEdit('chapter')">챕터 추가</BaseButton>
            </div>
          </div>
          <TabBar v-model="scope" label="교과서" :tabs="scopeTabs" />
          <LoadState :loading="detailLoading" :error="null" :ready="!detailLoading">
            <p v-if="!scopeChapters.length" class="py-6 text-center text-sm text-muted">챕터가 없습니다. 챕터 추가로 등록하세요.</p>
            <ol v-else class="flex flex-col divide-y divide-line">
              <li v-for="(c, i) in scopeChapters" :key="c.chapterId" class="flex flex-wrap items-center gap-3 py-2.5">
                <span class="w-7 text-center text-sm text-muted tabular-nums">{{ i + 1 }}</span>
                <div class="flex min-w-0 flex-1 flex-col">
                  <span class="font-medium text-ink">{{ c.title }} <StatusBadge v-if="c.useYn === 'N'">미사용</StatusBadge></span>
                  <span v-if="c.description" class="truncate text-[13px] text-muted">{{ c.description }}</span>
                </div>
                <div class="flex gap-1">
                  <button type="button" class="size-8 rounded-control border border-line text-sm disabled:opacity-30" :disabled="i === 0"
                    :aria-label="`${c.title} 위로`" @click="moveChapter(i, -1)">↑</button>
                  <button type="button" class="size-8 rounded-control border border-line text-sm disabled:opacity-30" :disabled="i === scopeChapters.length - 1"
                    :aria-label="`${c.title} 아래로`" @click="moveChapter(i, 1)">↓</button>
                </div>
                <button type="button" class="text-sm text-primary" @click="openEdit('chapter', c)">수정</button>
                <RouterLink :to="`/admin/chapters/${c.chapterId}/content`" class="text-sm text-primary">콘텐츠 편집</RouterLink>
              </li>
            </ol>
          </LoadState>
        </div>
      </section>
    </div>

    <BaseModal v-model:open="edit.open" :title="editTitle" width="md">
      <form id="edit-form" class="flex flex-col gap-4" novalidate @submit.prevent="saveEdit">
        <template v-if="edit.kind === 'subject'">
          <FormField id="ed-name" v-model="edit.name" label="과목명" required :maxlength="50" />
          <p class="text-sm text-muted">학년: {{ app.label('GRADE', grade) }}</p>
          <FormField id="ed-sort" v-model="edit.sortOrder" label="정렬 순서" type="number" />
        </template>
        <template v-else-if="edit.kind === 'textbook'">
          <FormField id="ed-publisher" v-model="edit.publisher" label="출판사" required :maxlength="50" />
          <FormField id="ed-name" v-model="edit.name" label="교과서명" required :maxlength="100" />
          <FormField id="ed-sort" v-model="edit.sortOrder" label="정렬 순서" type="number" />
        </template>
        <template v-else>
          <p v-if="!edit.id" class="text-sm text-muted">
            {{ scope === 'COMMON' ? '공통 챕터' : `${textbooks.find((t) => String(t.textbookId) === scope)?.name} 챕터` }}로 등록합니다(맨 뒤에 추가).
          </p>
          <FormField id="ed-title" v-model="edit.title" label="챕터명" required :maxlength="200" />
          <TextAreaField id="ed-desc" v-model="edit.description" label="설명" :rows="3" :maxlength="1000" />
          <div class="grid grid-cols-2 gap-3">
            <FormField id="ed-cv" v-model="edit.curriculumVersion" label="교육과정 버전(선택)" :maxlength="20" />
            <FormField id="ed-ac" v-model="edit.achievementCode" label="성취기준 코드(선택)" :maxlength="50" />
          </div>
        </template>
        <SelectField v-if="edit.id" id="ed-use" v-model="edit.useYn" label="사용 여부" :options="[{ value: 'Y', label: '사용' }, { value: 'N', label: '사용 안 함' }]" />
        <AlertBox v-if="edit.error" tone="error">{{ edit.error }}</AlertBox>
      </form>
      <template #actions>
        <BaseButton variant="secondary" block @click="edit.open = false">취소</BaseButton>
        <BaseButton type="submit" form="edit-form" block :loading="edit.saving">저장</BaseButton>
      </template>
    </BaseModal>
  </div>
</template>
