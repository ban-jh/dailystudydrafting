import { describe, expect, it } from 'vitest'
import { pageWindow } from './pagination'
import { buildMonthGrid, parseMonth, shiftMonth, toIsoDate } from './calendar'
import { email, password, required, sameAs, validate, verificationCode } from './validators'

describe('pageWindow', () => {
  it('현재 페이지를 가운데 둔다', () => {
    expect(pageWindow(7, 20)).toEqual([5, 6, 7, 8, 9])
  })
  it('처음과 끝에서는 범위 안으로 붙인다', () => {
    expect(pageWindow(1, 20)).toEqual([1, 2, 3, 4, 5])
    expect(pageWindow(20, 20)).toEqual([16, 17, 18, 19, 20])
  })
  it('전체 페이지가 적으면 전부 보여준다', () => {
    expect(pageWindow(2, 3)).toEqual([1, 2, 3])
    expect(pageWindow(1, 0)).toEqual([])
  })
})

describe('calendar', () => {
  it('2026년 12월은 화요일에 시작하고 5주다', () => {
    const weeks = buildMonthGrid('2026-12')
    expect(weeks).toHaveLength(5)
    expect(weeks[0][0]).toEqual({ date: '2026-11-29', day: 29, inMonth: false, weekday: 0 })
    expect(weeks[0][2]).toEqual({ date: '2026-12-01', day: 1, inMonth: true, weekday: 2 })
    expect(weeks[4][6]).toEqual({ date: '2027-01-02', day: 2, inMonth: false, weekday: 6 })
    expect(weeks.every((w) => w.length === 7)).toBe(true)
  })
  it('윤년 2월을 계산한다', () => {
    const days = buildMonthGrid('2028-02').flat().filter((d) => d.inMonth)
    expect(days).toHaveLength(29)
  })
  it('연도를 넘어 월을 옮긴다', () => {
    expect(shiftMonth('2026-12', 1)).toBe('2027-01')
    expect(shiftMonth('2027-01', -1)).toBe('2026-12')
  })
  it('잘못된 월은 거부한다', () => {
    expect(() => parseMonth('2026-13')).toThrow()
  })
  it('현지 날짜를 YYYY-MM-DD 로 만든다', () => {
    expect(toIsoDate(new Date(2026, 0, 5))).toBe('2026-01-05')
  })
})

describe('validators', () => {
  it('필수 입력', () => {
    expect(required('이름')(' ')).toBe('이름을(를) 입력하세요.')
    expect(required('이름')('김')).toBeNull()
  })
  it('이메일', () => {
    expect(email('student@example.com')).toBeNull()
    expect(email('student@example')).not.toBeNull()
    expect(email(`${'a'.repeat(95)}@b.com`)).not.toBeNull()
  })
  it('비밀번호는 8~64자, 2종 이상', () => {
    expect(password('abcd1234')).toBeNull()
    expect(password('abcd!@#$')).toBeNull()
    expect(password('abcdefgh')).not.toBeNull()
    expect(password('ab12')).not.toBeNull()
  })
  it('비밀번호 확인과 인증번호', () => {
    expect(sameAs(() => 'abcd1234')('abcd1234')).toBeNull()
    expect(sameAs(() => 'abcd1234')('abcd12345')).not.toBeNull()
    expect(verificationCode('123456')).toBeNull()
    expect(verificationCode('12345a')).not.toBeNull()
  })
  it('첫 번째 오류만 돌려준다', () => {
    expect(validate('', required('이메일'), email)).toBe('이메일을(를) 입력하세요.')
  })
})
