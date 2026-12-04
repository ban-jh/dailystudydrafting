/**
 * 문제 풀이 임시 보관(11_화면컨텐츠 ST-04: 이탈해도 입력 답안 유지).
 * 키에 콘텐츠 버전(packageId)을 넣어, 문제가 바뀌면 옛 답안을 쓰지 않는다.
 * 제출 중복 방지 키도 함께 보관해 같은 답안을 다시 보내면 서버가 1건만 저장한다.
 */
export interface AnswerValue {
  choiceId?: number | null
  answerText?: string
}

export interface QuizDraft {
  answers: Record<number, AnswerValue>
  idempotencyKey: string
  updatedAt: number
}

const PREFIX = 'ds:quiz:'
const MAX_AGE = 7 * 24 * 60 * 60 * 1000

export function draftKey(chapterId: number, set: string, packageId: number): string {
  return `${PREFIX}${chapterId}:${set}:${packageId}`
}

export function loadDraft(storage: Storage, key: string, now = Date.now()): QuizDraft | null {
  try {
    const raw = storage.getItem(key)
    if (!raw) return null
    const draft = JSON.parse(raw) as QuizDraft
    if (!draft.idempotencyKey || now - draft.updatedAt > MAX_AGE) {
      storage.removeItem(key)
      return null
    }
    return draft
  } catch {
    return null
  }
}

export function saveDraft(storage: Storage, key: string, draft: QuizDraft) {
  try {
    storage.setItem(key, JSON.stringify(draft))
  } catch {
    // 저장 공간이 없거나 막혀 있으면 화면 상태로만 유지한다
  }
}

export function clearDraft(storage: Storage, key: string) {
  try {
    storage.removeItem(key)
  } catch {
    // 무시
  }
}

export function isAnswered(a: AnswerValue | undefined): boolean {
  return !!a && (a.choiceId != null || (a.answerText ?? '').trim() !== '')
}

/** 답하지 않은 문항 번호(1부터) */
export function unansweredNumbers(questionIds: number[], answers: Record<number, AnswerValue>): number[] {
  return questionIds.map((id, i) => (isAnswered(answers[id]) ? 0 : i + 1)).filter((n) => n > 0)
}

/** 서버로 보낼 답안. 미응답 문항은 빼서 보낸다(서버가 오답 처리). */
export function toAnswerInputs(answers: Record<number, AnswerValue>) {
  return Object.entries(answers)
    .filter(([, a]) => isAnswered(a))
    .map(([id, a]) => ({ questionId: Number(id), choiceId: a.choiceId ?? null, answerText: a.answerText?.trim() || null }))
}
