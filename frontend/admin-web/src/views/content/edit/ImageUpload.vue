<script setup lang="ts">
/** 그림 첨부(학습자료·문항). 5MB 이하 PNG·JPEG·GIF·WEBP, 대체 텍스트 필수. 올린 뒤 본문에 넣을 마크다운을 알려준다. */
import { ref } from 'vue'
import BaseButton from '@shared/components/BaseButton.vue'
import { errorMessage } from '@shared/composables/useLoader'
import { adminApi } from '@/api'

const props = defineProps<{ ownerType: 'MATERIAL' | 'QUESTION'; ownerId: number }>()
const emit = defineEmits<{ uploaded: [] }>()

const file = ref<File | null>(null)
const altText = ref('')
const uploading = ref(false)
const message = ref<{ ok: boolean; text: string } | null>(null)
const inputId = `up-${props.ownerType}-${props.ownerId}`

function pick(e: Event) {
  const f = (e.target as HTMLInputElement).files?.[0] ?? null
  message.value = null
  if (f && f.size > 5 * 1024 * 1024) {
    message.value = { ok: false, text: '파일은 5MB 이하만 올릴 수 있습니다.' }
    file.value = null
    return
  }
  file.value = f
}

async function upload() {
  if (!file.value) {
    message.value = { ok: false, text: '그림 파일을 고르세요.' }
    return
  }
  if (!altText.value.trim()) {
    message.value = { ok: false, text: '대체 텍스트(그림 설명)를 입력하세요.' }
    return
  }
  uploading.value = true
  try {
    const saved = await adminApi.upload(file.value, props.ownerType, props.ownerId, altText.value.trim())
    message.value = { ok: true, text: `올렸습니다. 본문 사이에 넣으려면 ![${altText.value.trim()}](${saved.url}) 를 쓰세요.` }
    file.value = null
    altText.value = ''
    emit('uploaded')
  } catch (e) {
    message.value = { ok: false, text: errorMessage(e, '올리지 못했습니다.') }
  } finally {
    uploading.value = false
  }
}
</script>

<template>
  <div class="flex flex-col gap-2 rounded-control border border-dashed border-line-strong bg-canvas p-3">
    <div class="flex flex-wrap items-end gap-2">
      <label :for="inputId" class="flex flex-col gap-1 text-xs text-muted">그림 파일
        <input :id="inputId" type="file" accept="image/png,image/jpeg,image/gif,image/webp" class="text-sm text-ink" @change="pick" />
      </label>
      <label class="flex min-w-[220px] flex-1 flex-col gap-1 text-xs text-muted">대체 텍스트(필수)
        <input v-model="altText" maxlength="500" class="h-10 rounded-control border border-line-strong bg-surface px-2.5 text-sm text-ink" placeholder="예) 일차함수 y=2x+1 그래프" />
      </label>
      <BaseButton variant="secondary" :loading="uploading" @click="upload">그림 올리기</BaseButton>
    </div>
    <p v-if="message" class="text-[13px] break-all" :class="message.ok ? 'text-success' : 'text-danger'" role="status">{{ message.text }}</p>
  </div>
</template>
