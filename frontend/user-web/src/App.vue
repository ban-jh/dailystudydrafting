<script setup lang="ts">
import { onMounted } from 'vue'
import { useAppStore } from '@shared/stores/app'
import MaintenanceView from '@shared/views/MaintenanceView.vue'

/** 점검 모드면 모든 화면 대신 점검 안내를 보여준다(학생·학부모). */
const app = useAppStore()
onMounted(() => {
  app.loadStatus()
  app.loadCodes()
})
</script>

<template>
  <MaintenanceView v-if="app.maintenance" />
  <RouterView v-else />
</template>
