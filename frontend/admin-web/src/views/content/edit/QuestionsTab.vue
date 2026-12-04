<script setup lang="ts">
/** AD-03 문제 탭: 기초 확인/기본/심화별 목록, 객관식(선택지 2~5개·정답 1개)·단답형, 해설·난이도·출처. */
import { computed, reactive, ref } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import BaseModal from '@shared/components/BaseModal.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import FormField from '@shared/components/FormField.vue'
import QuestionCard from '@shared/components/QuestionCard.vue'
import SelectField from '@shared/components/SelectField.vue'
import TextAreaField from '@shared/components/TextAreaField.vue'
import { errorMessage } from '@shared/composables/useLoader'
import { QUESTION_SET_LABEL } from '@shared/utils/format'
import { adminApi, type PackageDetail, type Question, type QuestionInput } from '@/api'
import ImageUpload from './ImageUpload.vue'

const props = defineProps<{ detail: PackageDetail }>()
const emit = defineEmits<{ changed: [] }>()

const SETS = ['CHECK', 'BASIC', 'ADVANCED'] as const
const packageId = computed(() => props.detail.packageInfo.packageId)
const editable = computed(() => props.detail.packageInfo.editable)
const bySet = computed(() => Object.fromEntries(SETS.map((s) => [s, props.detail.questions.filter((q) => q.questionSet === s)])) as Record<string, Question[]>)

interface ChoiceForm { bodyMd: string; isCorrect: boolean }
const form = reactive({
  open: false, id: null as number | null, questionSet: 'BASIC', questionType: 'MULTIPLE_CHOICE', bodyMd: '',
  choices: [] as ChoiceForm[], answerText: '', explanationMd: '', difficulty: '' as string, source: '자체 제작',
  saving: false, error: '',
})
const deleteTarget = ref<Question | null>(null)
const deleting = ref(false)
const actionError = ref('')

function emptyChoices(): ChoiceForm[] {
  return [0, 1, 2, 3].map((i) => ({ bodyMd: '', isCorrect: i === 0 }))
}

function openForm(set: string, q?: Question) {
  Object.assign(form, {
    open: true, id: q?.questionId ?? null, questionSet: q?.questionSet ?? set, questionType: q?.questionType ?? 'MULTIPLE_CHOICE',
    bodyMd: q?.bodyMd ?? '', choices: q?.choices.length ? q.choices.map((c) => ({ bodyMd: c.bodyMd, isCorrect: c.isCorrect })) : emptyChoices(),
    answerText: q?.answerText ?? '', explanationMd: q?.explanationMd ?? '', difficulty: q?.difficulty ? String(q.difficulty) : '',
    source: q?.source ?? '자체 제작', error: '',
  })
}

function setCorrect(i: number) {
  form.choices = form.choices.map((c, j) => ({ ...c, isCorrect: i === j }))
}

function removeChoice(i: number) {
  const wasCorrect = form.choices[i].isCorrect
  form.choices = form.choices.filter((_, j) => j !== i)
  if (wasCorrect && form.choices.length) form.choices[0].isCorrect = true
}

function validateForm(): string {
  if (!form.bodyMd.trim()) return '문제를 입력하세요.'
  if (!form.explanationMd.trim()) return '해설을 입력하세요.'
  if (!form.source.trim()) return '출처를 입력하세요.'
  if (form.questionType === 'MULTIPLE_CHOICE') {
    if (form.choices.length < 2 || form.choices.length > 5) return '선택지는 2~5개여야 합니다.'
    if (form.choices.some((c) => !c.bodyMd.trim())) return '비어 있는 선택지가 있습니다.'
    if (new Set(form.choices.map((c) => c.bodyMd.trim())).size !== form.choices.length) return '같은 내용의 선택지가 있습니다.'
    if (form.choices.filter((c) => c.isCorrect).length !== 1) return '정답 선택지를 하나 고르세요.'
  } else if (!form.answerText.trim()) {
    return '단답형 정답을 입력하세요.'
  }
  return ''
}

async function save() {
  form.error = validateForm()
  if (form.error) return
  const body: QuestionInput = {
    questionSet: form.questionSet, questionType: form.questionType, bodyMd: form.bodyMd,
    answerText: form.questionType === 'SHORT_ANSWER' ? form.answerText.trim() : null, explanationMd: form.explanationMd,
    difficulty: form.difficulty ? Number(form.difficulty) : null, source: form.source.trim(),
    choices: form.questionType === 'MULTIPLE_CHOICE' ? form.choices.map((c) => ({ bodyMd: c.bodyMd.trim(), isCorrect: c.isCorrect })) : [],
  }
  form.saving = true
  try {
    if (form.id) await adminApi.updateQuestion(packageId.value, form.id, body)
    else await adminApi.addQuestion(packageId.value, body)
    form.open = false
    emit('changed')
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
    await adminApi.deleteQuestion(packageId.value, deleteTarget.value.questionId)
    emit('changed')
  } catch (e) {
    actionError.value = errorMessage(e)
  } finally {
    deleting.value = false
    deleteTarget.value = null
  }
}
</script>

<template>
  <div class="flex flex-col gap-5">
    <AlertBox v-if="actionError" tone="error">{{ actionError }}</AlertBox>
    <section v-for="s in SETS" :key="s" class="flex flex-col gap-3" :aria-labelledby="`qs-${s}`">
      <div class="flex items-center justify-between gap-2">
        <h2 :id="`qs-${s}`" class="text-lg font-bold text-ink">{{ QUESTION_SET_LABEL[s] }} 문제 <span class="text-muted tabular-nums">{{ bySet[s].length }}</span></h2>
        <BaseButton v-if="editable" variant="secondary" @click="openForm(s)">문항 추가</BaseButton>
      </div>
      <p v-if="!bySet[s].length" class="rounded-card border border-dashed border-line-strong bg-surface px-5 py-6 text-center text-sm text-muted">문항이 없습니다.</p>
      <article v-for="(q, i) in bySet[s]" :key="q.questionId" class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
        <QuestionCard :question="q" :number="i + 1" mode="preview" />
        <p class="text-[13px] text-muted">출처: {{ q.source }}<template v-if="q.difficulty"> · 난이도 {{ q.difficulty }}</template></p>
        <div v-if="editable" class="flex flex-col gap-2">
          <div class="flex gap-3">
            <button type="button" class="text-sm text-primary" @click="openForm(s, q)">수정</button>
            <button type="button" class="text-sm text-danger" @click="deleteTarget = q">삭제</button>
          </div>
          <ImageUpload owner-type="QUESTION" :owner-id="q.questionId" @uploaded="emit('changed')" />
        </div>
      </article>
    </section>

    <BaseModal v-model:open="form.open" :title="form.id ? '문항 수정' : '문항 추가'" width="md">
      <form id="question-form" class="flex max-h-[65vh] flex-col gap-4 overflow-y-auto pr-1" novalidate @submit.prevent="save">
        <div class="grid grid-cols-2 gap-3">
          <SelectField id="qf-set" v-model="form.questionSet" label="문항 구분" :options="SETS.map((v) => ({ value: v, label: QUESTION_SET_LABEL[v] }))" />
          <SelectField id="qf-type" v-model="form.questionType" label="유형" :options="[{ value: 'MULTIPLE_CHOICE', label: '객관식' }, { value: 'SHORT_ANSWER', label: '단답형' }]" />
        </div>
        <TextAreaField id="qf-body" v-model="form.bodyMd" label="문제(마크다운 + LaTeX)" required mono :rows="4" />
        <fieldset v-if="form.questionType === 'MULTIPLE_CHOICE'" class="flex flex-col gap-2">
          <legend class="mb-1 text-sm font-medium text-ink">선택지(2~5개, 정답 하나 선택)</legend>
          <div v-for="(c, i) in form.choices" :key="i" class="flex items-center gap-2">
            <input type="radio" name="qf-correct" :checked="c.isCorrect" class="size-4 accent-primary" :aria-label="`${i + 1}번을 정답으로`" @change="setCorrect(i)" />
            <span class="w-5 text-sm text-muted">{{ ['①', '②', '③', '④', '⑤'][i] }}</span>
            <input v-model="c.bodyMd" class="h-10 min-w-0 flex-1 rounded-control border border-line-strong bg-surface px-2.5 text-sm" :aria-label="`${i + 1}번 선택지`" />
            <button type="button" class="text-sm text-danger disabled:opacity-30" :disabled="form.choices.length <= 2" @click="removeChoice(i)">빼기</button>
          </div>
          <button v-if="form.choices.length < 5" type="button" class="self-start text-sm text-primary" @click="form.choices.push({ bodyMd: '', isCorrect: false })">선택지 추가</button>
        </fieldset>
        <FormField v-else id="qf-answer" v-model="form.answerText" label="정답" required :maxlength="200" hint="학생 답은 앞뒤 공백·대소문자를 무시하고 비교합니다." />
        <TextAreaField id="qf-expl" v-model="form.explanationMd" label="해설" required mono :rows="3" />
        <div class="grid grid-cols-2 gap-3">
          <SelectField id="qf-diff" v-model="form.difficulty" label="난이도(선택)"
            :options="[{ value: '', label: '지정 안 함' }, ...[1, 2, 3, 4, 5].map((n) => ({ value: String(n), label: String(n) }))]" />
          <FormField id="qf-source" v-model="form.source" label="출처" required :maxlength="500" />
        </div>
        <AlertBox v-if="form.error" tone="error">{{ form.error }}</AlertBox>
      </form>
      <template #actions>
        <BaseButton variant="secondary" block @click="form.open = false">취소</BaseButton>
        <BaseButton type="submit" form="question-form" block :loading="form.saving">저장</BaseButton>
      </template>
    </BaseModal>

    <ConfirmDialog :open="!!deleteTarget" title="문항을 삭제할까요?" tone="danger" confirm-label="삭제" :loading="deleting"
      @update:open="(v) => { if (!v) deleteTarget = null }" @confirm="remove">
      이 버전에서 문항과 선택지가 삭제됩니다.
    </ConfirmDialog>
  </div>
</template>
