<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useSessionStore } from '@shared/auth/session'
import BrandMark from '@shared/components/BrandMark.vue'
import { ADMIN_NAV } from '@/navigation'

/** 관리자 공통 레이아웃: 흰 사이드바 + 상단 바 (A안). 데스크톱 우선, 좁은 화면에서는 사이드바가 위로 쌓인다. */
const session = useSessionStore()
const router = useRouter()
const menuOpen = ref(false)

async function logout() {
  await session.logout()
  router.push('/admin/login')
}
</script>

<template>
  <div class="flex min-h-screen flex-wrap bg-canvas">
    <aside class="flex flex-[1_1_232px] flex-col gap-5 border-r border-line bg-surface px-3.5 py-5 md:max-w-[260px]">
      <RouterLink to="/admin" class="px-2 py-1" aria-label="관리자 첫 화면"><BrandMark admin /></RouterLink>
      <nav class="flex flex-col gap-0.5 text-[15px]" aria-label="관리자 메뉴">
        <template v-for="group in ADMIN_NAV" :key="group.group">
          <span class="px-3 pt-3.5 pb-1.5 text-xs font-bold text-muted">{{ group.group }}</span>
          <RouterLink v-for="item in group.items" :key="item.to" :to="item.to"
            class="rounded-lg px-3 py-2.5 text-body" active-class="!bg-primary-soft font-bold !text-primary">
            {{ item.label }}
          </RouterLink>
        </template>
      </nav>
    </aside>

    <div class="flex min-w-0 flex-[999_1_640px] flex-col">
      <header class="flex h-16 items-center justify-end border-b border-line bg-surface px-8">
        <div class="relative">
          <button type="button" class="h-10 px-2 text-sm font-medium" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">
            {{ session.user?.name }} ▾
          </button>
          <div v-if="menuOpen" class="absolute right-0 z-10 mt-2 w-44 overflow-hidden rounded-control border border-line bg-surface shadow-card">
            <!-- 관리자 개인정보 수정 = 비밀번호 변경 모달 (11_화면컨텐츠 공통 레이아웃), 2단계에서 연결 -->
            <button type="button" class="block w-full px-4 py-3 text-left text-sm hover:bg-subtle" @click="menuOpen = false">비밀번호 변경</button>
            <button type="button" class="block w-full px-4 py-3 text-left text-sm hover:bg-subtle" @click="logout">로그아웃</button>
          </div>
        </div>
      </header>
      <main class="p-8">
        <RouterView />
      </main>
    </div>
  </div>
</template>
