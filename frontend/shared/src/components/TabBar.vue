<script setup lang="ts" generic="K extends string">
/** 화면 안 탭. 키보드 좌우 화살표로 이동한다. */
const model = defineModel<K>({ required: true })
const props = defineProps<{ tabs: { key: K; label: string; badge?: string | number }[]; label: string }>()

function move(e: KeyboardEvent, index: number) {
  const delta = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? -1 : 0
  if (!delta) return
  e.preventDefault()
  const next = props.tabs[(index + delta + props.tabs.length) % props.tabs.length]
  model.value = next.key
  ;(e.currentTarget as HTMLElement).parentElement?.querySelectorAll<HTMLElement>('[role=tab]')[
    (index + delta + props.tabs.length) % props.tabs.length]?.focus()
}
</script>

<template>
  <div role="tablist" :aria-label="label" class="flex gap-1 overflow-x-auto border-b border-line">
    <button v-for="(t, i) in tabs" :key="t.key" type="button" role="tab" :aria-selected="model === t.key"
      :tabindex="model === t.key ? 0 : -1" @click="model = t.key" @keydown="move($event, i)"
      class="-mb-px flex shrink-0 items-center gap-1.5 border-b-2 px-4 py-3 text-[15px] whitespace-nowrap transition-colors"
      :class="model === t.key ? 'border-primary font-bold text-primary' : 'border-transparent text-muted hover:text-ink'">
      {{ t.label }}
      <span v-if="t.badge !== undefined && t.badge !== ''"
        class="rounded-full bg-subtle px-2 py-0.5 text-xs font-medium text-muted tabular-nums">{{ t.badge }}</span>
    </button>
  </div>
</template>
