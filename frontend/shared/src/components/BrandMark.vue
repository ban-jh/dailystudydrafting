<script setup lang="ts">
defineProps<{ admin?: boolean }>()
</script>

<template>
  <span class="inline-flex items-center gap-2.5">
    <span class="flex size-8 items-center justify-center rounded-[9px] bg-primary">
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2"
        stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M4 5h11a5 5 0 0 1 5 5v9H9a5 5 0 0 1-5-5z" />
        <path d="M9 10h7M9 14h5" />
      </svg>
    </span>
    <span class="font-bold whitespace-nowrap text-ink" :class="admin ? 'text-[17px]' : 'text-[19px]'">Daily Study</span>
    <span v-if="admin" class="rounded-md bg-ink px-2 py-1 text-xs font-bold text-white">Admin</span>
  </span>
</template>
