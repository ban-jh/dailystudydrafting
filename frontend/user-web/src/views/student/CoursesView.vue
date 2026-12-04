<script setup lang="ts">
/** ST-02 과목·챕터 선택: 수강 과목 탭(교과서명), 공개된 챕터만, 완료·진도는 표시하지 않는다. */
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import LoadState from '@shared/components/LoadState.vue'
import PageHeader from '@shared/components/PageHeader.vue'
import StateMessage from '@shared/components/StateMessage.vue'
import TabBar from '@shared/components/TabBar.vue'
import { useLoader } from '@shared/composables/useLoader'
import { studentApi } from '@/api'

const route = useRoute()
const router = useRouter()
const subjects = useLoader(() => studentApi.subjects())
const selected = ref<string>('')

const chapters = useLoader(() => studentApi.chapters(Number(selected.value)), { immediate: false })

watch(() => subjects.data.value, (list) => {
  if (!list?.length) return
  const fromQuery = String(route.query.subject ?? '')
  selected.value = list.some((s) => String(s.subjectId) === fromQuery) ? fromQuery : String(list[0].subjectId)
})

watch(selected, (id) => {
  if (!id) return
  router.replace({ query: { subject: id } })
  chapters.load()
})
</script>

<template>
  <div class="flex flex-col gap-6">
    <PageHeader title="과목·챕터 선택" description="공개된 챕터를 골라 학습할 수 있어요. 교과서 단원 순서대로 보여드려요." />

    <LoadState :loading="subjects.loading.value" :error="subjects.error.value" :ready="!!subjects.data.value" @retry="subjects.reload">
      <StateMessage v-if="!subjects.data.value?.length" title="등록한 수강 과목이 없습니다" description="학생 정보에서 수강 과목과 교과서를 먼저 등록하세요.">
        <RouterLink to="/student/profile#courses" class="inline-flex h-11 items-center rounded-button bg-primary px-5 text-sm font-bold text-white">과목 등록</RouterLink>
      </StateMessage>

      <template v-else>
        <TabBar v-model="selected" label="수강 과목"
          :tabs="subjects.data.value.map((s) => ({ key: String(s.subjectId), label: `${s.subjectName} · ${s.textbookName ?? '공통'}` }))" />

        <LoadState :loading="chapters.loading.value" :error="chapters.error.value" :ready="!!chapters.data.value" @retry="chapters.reload">
          <StateMessage v-if="!chapters.data.value?.length" title="아직 공개된 챕터가 없습니다"
            description="오늘의 학습으로 공개된 챕터부터 여기에 나타나요." />
          <ul v-else class="grid gap-3 md:grid-cols-2">
            <li v-for="c in chapters.data.value" :key="c.chapterId"
              class="flex flex-col gap-3 rounded-card border border-line bg-surface p-5">
              <div class="flex flex-col gap-1">
                <span class="text-[13px] text-muted">{{ c.textbookName ?? '공통' }}</span>
                <h2 class="text-[17px] font-bold text-ink">{{ c.title }}</h2>
                <p v-if="c.description" class="text-sm leading-relaxed text-body">{{ c.description }}</p>
              </div>
              <p class="text-[13px] text-muted tabular-nums">
                학습자료 {{ c.materialCount }} · 기초 확인 {{ c.checkCount }} · 기본 {{ c.basicCount }} · 심화 {{ c.advancedCount }}문항
              </p>
              <RouterLink :to="`/student/chapters/${c.chapterId}`"
                class="inline-flex h-11 items-center justify-center self-start rounded-button bg-primary px-5 text-sm font-bold text-white">학습하기</RouterLink>
            </li>
          </ul>
        </LoadState>
      </template>
    </LoadState>
  </div>
</template>
