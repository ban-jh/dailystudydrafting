<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    variant?: 'primary' | 'secondary' | 'dark' | 'danger'
    size?: 'md' | 'lg'
    type?: 'button' | 'submit'
    block?: boolean
    loading?: boolean
    disabled?: boolean
  }>(),
  { variant: 'primary', size: 'md', type: 'button' },
)

const variantClass = {
  primary: 'bg-primary text-white hover:bg-primary-strong',
  secondary: 'border border-line-strong bg-surface text-ink hover:bg-subtle',
  dark: 'bg-ink text-white hover:bg-black',
  danger: 'bg-danger text-white hover:brightness-95',
}

const classes = computed(() => [
  'inline-flex items-center justify-center gap-2 rounded-button font-bold transition-colors disabled:cursor-not-allowed disabled:opacity-50',
  props.size === 'lg' ? 'h-[52px] px-6 text-base' : 'h-11 px-4 text-sm',
  props.block ? 'w-full' : '',
  variantClass[props.variant],
])
</script>

<template>
  <!-- loading 중에는 중복 클릭을 막는다 (11_화면컨텐츠 공통 상태 처리) -->
  <button :type="type" :class="classes" :disabled="disabled || loading" :aria-busy="loading || undefined">
    <slot />
  </button>
</template>
