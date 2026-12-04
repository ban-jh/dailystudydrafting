<script setup lang="ts">
import NotFoundView from '@shared/views/NotFoundView.vue'
import { ADMIN_HOME } from '@/navigation'
</script>

<template>
  <NotFoundView :home-path="ADMIN_HOME" />
</template>
