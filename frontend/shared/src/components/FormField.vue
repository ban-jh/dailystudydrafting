<script setup lang="ts">
/** 한 줄 입력 + 라벨 + 오류/도움 문구. 오류가 있으면 빨간 테두리와 문구를 보여준다. */
const model = defineModel<string>({ default: '' })

defineProps<{
  id: string
  label: string
  type?: string
  autocomplete?: string
  error?: string
  hint?: string
  required?: boolean
  disabled?: boolean
  placeholder?: string
  maxlength?: number
  inputmode?: 'text' | 'numeric' | 'email' | 'tel'
}>()
</script>

<template>
  <div class="flex flex-col gap-2">
    <label :for="id" class="text-sm font-medium text-ink">
      {{ label }}<span v-if="required" class="ml-0.5 text-danger" aria-hidden="true">*</span>
    </label>
    <div class="flex gap-2">
      <input
        :id="id"
        v-model="model"
        :type="type ?? 'text'"
        :autocomplete="autocomplete"
        :required="required"
        :disabled="disabled"
        :placeholder="placeholder"
        :maxlength="maxlength"
        :inputmode="inputmode"
        :aria-invalid="error ? 'true' : undefined"
        :aria-describedby="error || hint ? `${id}-msg` : undefined"
        class="h-12 min-w-0 flex-1 rounded-control border bg-surface px-3.5 text-[15px] text-ink outline-none focus:border-primary disabled:bg-subtle disabled:text-muted"
        :class="error ? 'border-2 border-danger' : 'border-line-strong'"
      />
      <slot name="append" />
    </div>
    <span v-if="error" :id="`${id}-msg`" class="text-[13px] text-danger">{{ error }}</span>
    <span v-else-if="hint" :id="`${id}-msg`" class="text-[13px] text-muted">{{ hint }}</span>
  </div>
</template>
