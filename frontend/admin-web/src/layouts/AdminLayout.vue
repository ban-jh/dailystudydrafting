<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useSessionStore } from '@shared/auth/session'
import BaseModal from '@shared/components/BaseModal.vue'
import BrandMark from '@shared/components/BrandMark.vue'
import ChangePasswordForm from '@shared/components/ChangePasswordForm.vue'
import { useAppStore } from '@shared/stores/app'
import { ADMIN_NAV } from '@/navigation'

/** 관리자 공통 레이아웃: 흰 사이드바 + 상단 바 (A안). 메뉴는 권한이 반영된 API 응답으로 그린다. */
const session = useSessionStore()
const app = useAppStore()
const router = useRouter()
const menuOpen = ref(false)
const passwordOpen = ref(false)

const nav = computed(() =>
  session.menus.length > 0
    ? session.menus.map((g) => ({ group: g.name, items: g.children.map((c) => ({ label: c.name, to: c.path })) }))
    : ADMIN_NAV,
)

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
        <template v-for="group in nav" :key="group.group">
          <span class="px-3 pt-3.5 pb-1.5 text-xs font-bold text-muted">{{ group.group }}</span>
          <RouterLink v-for="item in group.items" :key="item.to" :to="item.to"
            class="rounded-lg px-3 py-2.5 text-body" active-class="!bg-primary-soft font-bold !text-primary">
            {{ item.label }}
          </RouterLink>
        </template>
      </nav>
    </aside>

    <div class="flex min-w-0 flex-[999_1_640px] flex-col">
      <header class="flex h-16 items-center justify-between gap-3 border-b border-line bg-surface px-4 md:px-8">
        <p v-if="app.maintenance" class="rounded-full bg-warning-soft px-3 py-1 text-sm font-medium text-warning">
          점검 모드 켜짐 · 학생·학부모는 점검 화면을 보고 있습니다
        </p>
        <span v-else />
        <div class="relative">
          <button type="button" class="h-10 px-2 text-sm font-medium" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">
            {{ session.user?.name }} ▾
          </button>
          <div v-if="menuOpen" class="absolute right-0 z-10 mt-2 w-44 overflow-hidden rounded-control border border-line bg-surface shadow-card">
            <button type="button" class="block w-full px-4 py-3 text-left text-sm hover:bg-subtle" @click="passwordOpen = true; menuOpen = false">비밀번호 변경</button>
            <button type="button" class="block w-full px-4 py-3 text-left text-sm hover:bg-subtle" @click="logout">로그아웃</button>
          </div>
        </div>
      </header>
      <main class="min-w-0 p-4 md:p-8">
        <RouterView />
      </main>
    </div>

    <BaseModal v-model:open="passwordOpen" title="비밀번호 변경">
      <ChangePasswordForm />
      <template #actions>
        <button type="button" class="h-11 w-full rounded-button border border-line-strong text-sm" @click="passwordOpen = false">닫기</button>
      </template>
    </BaseModal>
  </div>
</template>
