<script setup lang="ts">
import { useId } from 'vue'

const open = defineModel<boolean>('open', { default: false })
defineProps<{ title: string; width?: 'sm' | 'md' }>()

const titleId = useId()
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/55 p-6"
      @click.self="open = false" @keydown.esc="open = false">
      <div role="dialog" aria-modal="true" :aria-labelledby="titleId"
        class="flex w-full flex-col gap-5 rounded-dialog bg-surface p-8 shadow-dialog"
        :class="width === 'md' ? 'max-w-[520px]' : 'max-w-[440px]'">
        <h2 :id="titleId" class="text-[22px] font-bold text-ink">{{ title }}</h2>
        <div class="text-[15px] leading-relaxed text-body"><slot /></div>
        <div class="flex gap-2.5"><slot name="actions" /></div>
      </div>
    </div>
  </Teleport>
</template>
