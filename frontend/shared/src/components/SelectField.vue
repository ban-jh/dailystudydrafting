<script setup lang="ts" generic="V extends string | number | null">
/** 선택 상자 + 라벨. options 의 value 는 문자열·숫자·null(전체/선택 안 함). */
const model = defineModel<V>()

defineProps<{
  id: string
  label: string
  options: { value: V; label: string }[]
  error?: string
  required?: boolean
  disabled?: boolean
  compact?: boolean
}>()
</script>

<template>
  <div class="flex flex-col" :class="compact ? 'gap-1' : 'gap-2'">
    <label :for="id" :class="compact ? 'text-xs text-muted' : 'text-sm font-medium text-ink'">
      {{ label }}<span v-if="required" class="ml-0.5 text-danger" aria-hidden="true">*</span>
    </label>
    <select :id="id" v-model="model" :disabled="disabled" :aria-invalid="error ? 'true' : undefined"
      class="rounded-control border bg-surface px-3 text-ink outline-none focus:border-primary disabled:bg-subtle"
      :class="[compact ? 'h-10 min-w-[120px] text-sm' : 'h-12 text-[15px]', error ? 'border-2 border-danger' : 'border-line-strong']">
      <option v-for="o in options" :key="String(o.value)" :value="o.value">{{ o.label }}</option>
    </select>
    <span v-if="error" class="text-[13px] text-danger">{{ error }}</span>
  </div>
</template>
