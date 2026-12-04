<script setup lang="ts">
import { onMounted } from 'vue'
import { useAppStore } from '@shared/stores/app'

/** 관리자는 점검 모드에서도 일한다. 상태·공통코드만 미리 받아 둔다. */
const app = useAppStore()
onMounted(() => {
  app.loadStatus()
  app.loadCodes()
})
</script>

<template>
  <RouterView />
</template>
