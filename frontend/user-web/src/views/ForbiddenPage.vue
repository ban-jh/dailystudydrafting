<script setup lang="ts">
import { computed } from 'vue'
import { useSessionStore } from '@shared/auth/session'
import ForbiddenView from '@shared/views/ForbiddenView.vue'
import { HOME_BY_ROLE } from '@/navigation'

const session = useSessionStore()
const home = computed(() => (session.role ? HOME_BY_ROLE[session.role] : '/login'))
</script>

<template>
  <ForbiddenView :home-path="home" />
</template>
