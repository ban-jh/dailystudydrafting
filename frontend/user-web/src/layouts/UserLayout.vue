<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useSessionStore } from '@shared/auth/session'
import BrandMark from '@shared/components/BrandMark.vue'
import NoticeBanner from '@shared/components/NoticeBanner.vue'
import { NAV_BY_ROLE, PROFILE_BY_ROLE } from '@/navigation'

/** 사용자 공통 레이아웃: 상단 서비스명·역할별 메뉴·사용자 메뉴 (A안) */
const session = useSessionStore()
const router = useRouter()
const menuOpen = ref(false)
const mobileNavOpen = ref(false)

const role = computed(() => (session.role === 'PARENT' ? 'PARENT' : 'STUDENT'))
const nav = computed(() =>
  session.menus.length > 0
    ? session.menus.map((m) => ({ label: m.name, to: m.path }))
    : NAV_BY_ROLE[role.value],
)
const initial = computed(() => session.user?.name.slice(0, 1) ?? '')

async function logout() {
  await session.logout()
  router.push('/login')
}
</script>

<template>
  <div class="min-h-screen bg-canvas">
    <header class="border-b border-line bg-surface">
      <div class="mx-auto flex min-h-16 max-w-[1280px] flex-wrap items-center justify-between gap-3 px-4 md:px-8">
        <div class="flex items-center gap-9">
          <RouterLink to="/" aria-label="Daily Study 홈"><BrandMark /></RouterLink>
          <nav class="hidden gap-1 text-[15px] md:flex" aria-label="주 메뉴">
            <RouterLink v-for="item in nav" :key="item.to" :to="item.to"
              class="rounded-lg px-3.5 py-2.5 text-body"
              active-class="!bg-primary-soft font-bold !text-primary">{{ item.label }}</RouterLink>
          </nav>
        </div>
        <div class="flex items-center gap-2">
          <button type="button" class="flex size-11 items-center justify-center rounded-control border border-line md:hidden"
            :aria-expanded="mobileNavOpen" aria-label="메뉴 열기" @click="mobileNavOpen = !mobileNavOpen">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h16" /></svg>
          </button>
          <div class="relative">
            <button type="button" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen"
              class="flex h-10 items-center gap-2 rounded-full border border-line bg-surface pr-3.5 pl-1.5 text-sm text-ink">
              <span class="flex size-7 items-center justify-center rounded-full bg-primary-soft text-[13px] font-bold text-primary">{{ initial }}</span>
              {{ session.user?.name }}
            </button>
            <div v-if="menuOpen" class="absolute right-0 z-10 mt-2 w-44 overflow-hidden rounded-control border border-line bg-surface shadow-card">
              <RouterLink :to="PROFILE_BY_ROLE[role]" class="block px-4 py-3 text-sm hover:bg-subtle" @click="menuOpen = false">개인정보 수정</RouterLink>
              <button type="button" class="block w-full px-4 py-3 text-left text-sm hover:bg-subtle" @click="logout">로그아웃</button>
            </div>
          </div>
        </div>
        <nav v-if="mobileNavOpen" class="flex w-full flex-col pb-3 md:hidden" aria-label="주 메뉴">
          <RouterLink v-for="item in nav" :key="item.to" :to="item.to" class="rounded-lg px-3 py-3 text-body"
            active-class="!bg-primary-soft font-bold !text-primary" @click="mobileNavOpen = false">{{ item.label }}</RouterLink>
        </nav>
      </div>
    </header>
    <NoticeBanner />
    <main class="mx-auto max-w-[1120px] px-4 py-8 md:px-6 md:py-10">
      <RouterView />
    </main>
  </div>
</template>
