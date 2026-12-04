<script setup lang="ts">
/** 마크다운·수식 뷰어 (학습자료, 문항, 해설). 첨부 이미지는 본문 아래에 대체 텍스트와 함께 보여준다. */
import 'katex/dist/katex.min.css'
import { computed } from 'vue'
import { renderMarkdown } from '../utils/markdown'

export interface AttachmentItem {
  attachmentId: number
  url: string
  altText?: string | null
}

const props = defineProps<{ source: string | null | undefined; attachments?: AttachmentItem[]; compact?: boolean }>()
const html = computed(() => renderMarkdown(props.source))
</script>

<template>
  <div class="flex flex-col gap-3">
    <!-- eslint-disable-next-line vue/no-v-html -- renderMarkdown 이 DOMPurify 로 정리한 HTML -->
    <div class="md-body" :class="compact ? 'text-[15px]' : 'text-base'" v-html="html" />
    <figure v-for="a in attachments ?? []" :key="a.attachmentId" class="flex flex-col gap-1.5">
      <img :src="a.url" :alt="a.altText ?? ''" class="max-h-[420px] w-auto max-w-full rounded-control border border-line object-contain" loading="lazy" />
      <figcaption v-if="a.altText" class="text-[13px] text-muted">{{ a.altText }}</figcaption>
    </figure>
  </div>
</template>

<style scoped>
.md-body {
  color: var(--color-body);
  line-height: 1.75;
  overflow-wrap: anywhere;
}
.md-body :deep(h1),
.md-body :deep(h2),
.md-body :deep(h3) {
  color: var(--color-ink);
  font-weight: 700;
  line-height: 1.4;
  margin: 1.1em 0 0.5em;
}
.md-body :deep(h1) { font-size: 1.35em; }
.md-body :deep(h2) { font-size: 1.2em; }
.md-body :deep(h3) { font-size: 1.08em; }
.md-body :deep(:first-child) { margin-top: 0; }
.md-body :deep(p) { margin: 0.6em 0; }
.md-body :deep(ul),
.md-body :deep(ol) { margin: 0.6em 0; padding-left: 1.4em; }
.md-body :deep(ul) { list-style: disc; }
.md-body :deep(ol) { list-style: decimal; }
.md-body :deep(code) { background: var(--color-subtle); border-radius: 6px; padding: 0.1em 0.35em; font-size: 0.92em; }
.md-body :deep(pre) { background: var(--color-subtle); border-radius: 10px; padding: 0.8em 1em; overflow-x: auto; }
.md-body :deep(blockquote) { border-left: 3px solid var(--color-line-strong); padding-left: 0.9em; color: var(--color-muted); }
.md-body :deep(table) { border-collapse: collapse; display: block; overflow-x: auto; }
.md-body :deep(th),
.md-body :deep(td) { border: 1px solid var(--color-line); padding: 0.4em 0.7em; }
.md-body :deep(img) { max-width: 100%; border-radius: 10px; }
.md-body :deep(.katex-display) { overflow-x: auto; overflow-y: hidden; padding: 0.2em 0; }
</style>
