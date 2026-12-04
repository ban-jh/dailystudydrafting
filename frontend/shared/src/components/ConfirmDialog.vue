<script setup lang="ts">
/**
 * 확인창. 되돌리기 어려운 동작(승인·반려·게시 취소·연결 해제·삭제 등) 전에 띄운다.
 * 처리 중(loading)에는 버튼을 막고, 끝나면 호출한 쪽에서 open 을 false 로 바꾼다.
 */
import BaseModal from './BaseModal.vue'
import BaseButton from './BaseButton.vue'

const open = defineModel<boolean>('open', { default: false })

withDefaults(
  defineProps<{
    title: string
    message?: string
    confirmLabel?: string
    cancelLabel?: string
    tone?: 'primary' | 'danger'
    loading?: boolean
  }>(),
  { confirmLabel: '확인', cancelLabel: '취소', tone: 'primary', loading: false },
)

const emit = defineEmits<{ confirm: []; cancel: [] }>()

function cancel() {
  open.value = false
  emit('cancel')
}
</script>

<template>
  <BaseModal v-model:open="open" :title="title">
    <slot>{{ message }}</slot>
    <template #actions>
      <BaseButton variant="secondary" block :disabled="loading" @click="cancel">{{ cancelLabel }}</BaseButton>
      <BaseButton :variant="tone" block :loading="loading" @click="emit('confirm')">{{ confirmLabel }}</BaseButton>
    </template>
  </BaseModal>
</template>
