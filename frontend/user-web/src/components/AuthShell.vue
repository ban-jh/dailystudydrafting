<script setup lang="ts">
/** 로그인 전 화면 틀: 상단 서비스명 + 가운데 카드 (AU-02·03·05) */
import BrandMark from '@shared/components/BrandMark.vue'

defineProps<{ title: string; description?: string; wide?: boolean }>()
</script>

<template>
  <div class="flex min-h-screen flex-col bg-canvas">
    <header class="flex h-16 items-center justify-between border-b border-line bg-surface px-4 md:px-8">
      <RouterLink to="/login" aria-label="로그인 화면으로"><BrandMark /></RouterLink>
      <RouterLink to="/login" class="text-sm text-primary">로그인</RouterLink>
    </header>
    <main class="flex flex-1 justify-center px-4 py-10 md:py-14">
      <section class="flex w-full flex-col gap-6 self-start rounded-[20px] border border-line bg-surface p-6 md:p-10"
        :class="wide ? 'max-w-[640px]' : 'max-w-[480px]'">
        <div class="flex flex-col gap-1.5">
          <h1 class="text-[26px] font-bold text-ink">{{ title }}</h1>
          <p v-if="description" class="text-[15px] leading-relaxed text-muted">{{ description }}</p>
        </div>
        <slot />
      </section>
    </main>
  </div>
</template>
