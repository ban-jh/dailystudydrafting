<script setup lang="ts">
const model = defineModel<string>({ default: '' })

defineProps<{
  id: string
  label: string
  type?: string
  autocomplete?: string
  error?: string
  hint?: string
}>()
</script>

<template>
  <div class="flex flex-col gap-2">
    <label :for="id" class="text-sm font-medium text-ink">{{ label }}</label>
    <input
      :id="id"
      v-model="model"
      :type="type ?? 'text'"
      :autocomplete="autocomplete"
      :aria-invalid="error ? 'true' : undefined"
      :aria-describedby="error || hint ? `${id}-msg` : undefined"
      class="h-12 rounded-control border bg-surface px-3.5 text-[15px] text-ink outline-none focus:border-primary"
      :class="error ? 'border-2 border-danger' : 'border-line-strong'"
    />
    <span v-if="error" :id="`${id}-msg`" class="text-[13px] text-danger">{{ error }}</span>
    <span v-else-if="hint" :id="`${id}-msg`" class="text-[13px] text-muted">{{ hint }}</span>
  </div>
</template>
