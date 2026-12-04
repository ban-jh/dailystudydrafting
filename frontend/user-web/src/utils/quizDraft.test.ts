import { describe, expect, it } from 'vitest'
import { clearDraft, draftKey, loadDraft, saveDraft, toAnswerInputs, unansweredNumbers } from './quizDraft'

class MemoryStorage implements Storage {
  private map = new Map<string, string>()
  get length() { return this.map.size }
  clear() { this.map.clear() }
  getItem(k: string) { return this.map.get(k) ?? null }
  key(i: number) { return [...this.map.keys()][i] ?? null }
  removeItem(k: string) { this.map.delete(k) }
  setItem(k: string, v: string) { this.map.set(k, v) }
}

describe('quizDraft', () => {
  it('버전(packageId)이 키에 들어간다', () => {
    expect(draftKey(3, 'BASIC', 10)).not.toBe(draftKey(3, 'BASIC', 11))
  })

  it('저장한 답안과 제출 키를 다시 읽는다', () => {
    const s = new MemoryStorage()
    const key = draftKey(1, 'BASIC', 5)
    saveDraft(s, key, { answers: { 7: { choiceId: 70 } }, idempotencyKey: 'k1', updatedAt: 1000 })
    expect(loadDraft(s, key, 2000)).toEqual({ answers: { 7: { choiceId: 70 } }, idempotencyKey: 'k1', updatedAt: 1000 })
    clearDraft(s, key)
    expect(loadDraft(s, key)).toBeNull()
  })

  it('7일이 지난 임시 답안은 버린다', () => {
    const s = new MemoryStorage()
    const key = draftKey(1, 'BASIC', 5)
    saveDraft(s, key, { answers: {}, idempotencyKey: 'k', updatedAt: 0 })
    expect(loadDraft(s, key, 8 * 24 * 60 * 60 * 1000)).toBeNull()
  })

  it('미응답 문항 번호와 보낼 답안', () => {
    const answers = { 1: { choiceId: 11 }, 2: { answerText: '  ' }, 3: { answerText: ' 7 ' } }
    expect(unansweredNumbers([1, 2, 3, 4], answers)).toEqual([2, 4])
    expect(toAnswerInputs(answers)).toEqual([
      { questionId: 1, choiceId: 11, answerText: null },
      { questionId: 3, choiceId: null, answerText: '7' },
    ])
  })
})
