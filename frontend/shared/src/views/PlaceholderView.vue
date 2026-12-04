<script setup lang="ts">
import { useRoute } from 'vue-router'
import StateMessage from '../components/StateMessage.vue'

/** 아직 구현하지 않은 화면. 라우트 meta 의 화면 ID·제목을 보여준다. */
const route = useRoute()
</script>

<template>
  <div class="flex flex-col gap-6">
    <h1 class="text-[28px] font-bold text-ink">{{ route.meta.title }}</h1>
    <StateMessage :title="`${route.meta.screenId ?? ''} 준비 중`"
      description="화면 배치는 docs/21_화면설계서, 시각 디자인은 docs/23_디자인시안 A안을 따릅니다." />
  </div>
</template>
