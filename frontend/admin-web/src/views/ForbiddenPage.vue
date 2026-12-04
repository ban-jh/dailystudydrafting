<script setup lang="ts">
import ForbiddenView from '@shared/views/ForbiddenView.vue'
import { ADMIN_HOME } from '@/navigation'
</script>

<template>
  <ForbiddenView :home-path="ADMIN_HOME" />
</template>
