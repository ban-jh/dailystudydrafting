<script setup lang="ts">
/** 여러 줄 입력 + 라벨. mono 이면 마크다운 편집용 고정폭 글꼴. */
const model = defineModel<string>({ default: '' })

defineProps<{
  id: string
  label: string
  rows?: number
  error?: string
  hint?: string
  required?: boolean
  mono?: boolean
  placeholder?: string
  maxlength?: number
}>()
</script>

<template>
  <div class="flex flex-col gap-2">
    <label :for="id" class="text-sm font-medium text-ink">
      {{ label }}<span v-if="required" class="ml-0.5 text-danger" aria-hidden="true">*</span>
    </label>
    <textarea :id="id" v-model="model" :rows="rows ?? 4" :placeholder="placeholder" :maxlength="maxlength"
      :aria-invalid="error ? 'true' : undefined" :aria-describedby="error || hint ? `${id}-msg` : undefined"
      class="rounded-control border bg-surface px-3.5 py-3 text-[15px] leading-relaxed text-ink outline-none focus:border-primary"
      :class="[mono ? 'font-mono text-[14px]' : '', error ? 'border-2 border-danger' : 'border-line-strong']" />
    <span v-if="error" :id="`${id}-msg`" class="text-[13px] text-danger">{{ error }}</span>
    <span v-else-if="hint" :id="`${id}-msg`" class="text-[13px] text-muted">{{ hint }}</span>
  </div>
</template>
