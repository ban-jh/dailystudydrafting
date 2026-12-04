<script setup lang="ts">
/** AD-03 학습자료 탭: 제목·본문(마크다운+LaTeX, 미리보기)·출처, 그림 첨부(5MB, 대체 텍스트 필수), 등록·수정·삭제. */
import { computed, reactive, ref } from 'vue'
import AlertBox from '@shared/components/AlertBox.vue'
import BaseButton from '@shared/components/BaseButton.vue'
import ConfirmDialog from '@shared/components/ConfirmDialog.vue'
import FormField from '@shared/components/FormField.vue'
import MarkdownView from '@shared/components/MarkdownView.vue'
import StateMessage from '@shared/components/StateMessage.vue'
import TextAreaField from '@shared/components/TextAreaField.vue'
import { errorMessage, useLeaveGuard } from '@shared/composables/useLoader'
import { adminApi, type Material, type PackageDetail } from '@/api'
import ImageUpload from './ImageUpload.vue'

const props = defineProps<{ detail: PackageDetail }>()
const emit = defineEmits<{ changed: [] }>()

const packageId = computed(() => props.detail.packageInfo.packageId)
const editable = computed(() => props.detail.packageInfo.editable)

const form = reactive({ open: false, id: null as number | null, title: '', bodyMd: '', source: '자체 제작', saving: false, error: '' })
const initial = ref('')
const dirty = computed(() => form.open && JSON.stringify([form.title, form.bodyMd, form.source]) !== initial.value)
useLeaveGuard(dirty)
const deleteTarget = ref<Material | null>(null)
const deleting = ref(false)
const actionError = ref('')

function openForm(m?: Material) {
  Object.assign(form, { open: true, id: m?.materialId ?? null, title: m?.title ?? '', bodyMd: m?.bodyMd ?? '', source: m?.source ?? '자체 제작', error: '' })
  initial.value = JSON.stringify([form.title, form.bodyMd, form.source])
}

async function save() {
  form.error = ''
  if (!form.title.trim() || !form.bodyMd.trim() || !form.source.trim()) {
    form.error = '제목·본문·출처를 모두 입력하세요.'
    return
  }
  form.saving = true
  try {
    const body = { title: form.title.trim(), bodyMd: form.bodyMd, source: form.source.trim() }
    if (form.id) await adminApi.updateMaterial(packageId.value, form.id, body)
    else await adminApi.addMaterial(packageId.value, body)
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
    await adminApi.deleteMaterial(packageId.value, deleteTarget.value.materialId)
    deleteTarget.value = null
    emit('changed')
  } catch (e) {
    actionError.value = errorMessage(e)
    deleteTarget.value = null
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <div class="flex flex-col gap-4">
    <div v-if="editable && !form.open"><BaseButton @click="openForm()">학습자료 추가</BaseButton></div>
    <AlertBox v-if="actionError" tone="error">{{ actionError }}</AlertBox>

    <section v-if="form.open" class="flex flex-col gap-4 rounded-card border-2 border-primary bg-surface p-5" aria-label="학습자료 편집">
      <h2 class="text-lg font-bold text-ink">{{ form.id ? '학습자료 수정' : '학습자료 추가' }}</h2>
      <FormField id="mt-title" v-model="form.title" label="제목" required :maxlength="200" />
      <div class="grid gap-4 lg:grid-cols-2">
        <TextAreaField id="mt-body" v-model="form.bodyMd" label="본문(마크다운 + LaTeX)" required mono :rows="16"
          hint="수식은 $a^2+b^2$ 처럼 $ 로 감싸고, 블록 수식은 $$ 로 감쌉니다. 그림은 저장 후 첨부합니다." />
        <div class="flex flex-col gap-2">
          <span class="text-sm font-medium text-ink">미리보기</span>
          <div class="min-h-[200px] rounded-control border border-line bg-canvas p-4"><MarkdownView :source="form.bodyMd" /></div>
        </div>
      </div>
      <FormField id="mt-source" v-model="form.source" label="출처" required :maxlength="500" hint="자체 제작이면 '자체 제작', 외부 자료는 이용 허가를 확인한 뒤 출처를 적습니다." />
      <AlertBox v-if="form.error" tone="error">{{ form.error }}</AlertBox>
      <div class="flex gap-2">
        <BaseButton :loading="form.saving" @click="save">저장</BaseButton>
        <BaseButton variant="secondary" @click="form.open = false">취소</BaseButton>
      </div>
    </section>

    <StateMessage v-if="!detail.materials.length && !form.open" title="학습자료가 없습니다" description="챕터의 핵심 내용을 1건 이상 등록하세요." />

    <article v-for="m in detail.materials" :key="m.materialId" class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
      <div class="flex flex-wrap items-start justify-between gap-2">
        <h3 class="text-lg font-bold text-ink">{{ m.title }}</h3>
        <div v-if="editable" class="flex gap-2">
          <button type="button" class="text-sm text-primary" @click="openForm(m)">수정</button>
          <button type="button" class="text-sm text-danger" @click="deleteTarget = m">삭제</button>
        </div>
      </div>
      <MarkdownView :source="m.bodyMd" :attachments="m.attachments" />
      <p class="text-[13px] text-muted">출처: {{ m.source }}</p>
      <ImageUpload v-if="editable" owner-type="MATERIAL" :owner-id="m.materialId" @uploaded="emit('changed')" />
    </article>

    <ConfirmDialog :open="!!deleteTarget" title="학습자료를 삭제할까요?" tone="danger" confirm-label="삭제" :loading="deleting"
      @update:open="(v) => { if (!v) deleteTarget = null }" @confirm="remove">
      {{ deleteTarget?.title }} 자료와 첨부 그림이 이 버전에서 삭제됩니다.
    </ConfirmDialog>
  </div>
</template>
