/**
 * 달력용 날짜 계산. 날짜는 화면·API 모두 'YYYY-MM-DD', 월은 'YYYY-MM' 문자열로 다룬다.
 * 시간대 영향을 받지 않도록 내부 계산은 UTC 기준 Date 로 한다.
 */

export interface CalendarDay {
  /** YYYY-MM-DD */
  date: string
  day: number
  /** 표시 중인 달의 날짜인지 (앞뒤 달 날짜는 false) */
  inMonth: boolean
  /** 0 = 일요일 ... 6 = 토요일 */
  weekday: number
}

const pad = (n: number) => String(n).padStart(2, '0')

/** 브라우저 현지 시각 기준 YYYY-MM-DD (오늘 날짜 표시용) */
export function toIsoDate(d: Date): string {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

export function toMonth(date: string): string {
  return date.slice(0, 7)
}

export function parseMonth(month: string): { year: number; month: number } {
  const m = /^(\d{4})-(\d{2})$/.exec(month)
  if (!m) throw new Error(`잘못된 월 형식: ${month}`)
  const value = Number(m[2])
  if (value < 1 || value > 12) throw new Error(`잘못된 월 형식: ${month}`)
  return { year: Number(m[1]), month: value }
}

/** 월을 delta 만큼 옮긴다. shiftMonth('2026-12', 1) → '2027-01' */
export function shiftMonth(month: string, delta: number): string {
  const { year, month: m } = parseMonth(month)
  const d = new Date(Date.UTC(year, m - 1 + delta, 1))
  return `${d.getUTCFullYear()}-${pad(d.getUTCMonth() + 1)}`
}

/** 일요일 시작 주 단위 달력. 그 달을 덮는 주만 만든다(4~6주). */
export function buildMonthGrid(month: string): CalendarDay[][] {
  const { year, month: m } = parseMonth(month)
  const first = new Date(Date.UTC(year, m - 1, 1))
  const last = new Date(Date.UTC(year, m, 0))
  const start = new Date(first)
  start.setUTCDate(1 - first.getUTCDay())
  const end = new Date(last)
  end.setUTCDate(last.getUTCDate() + (6 - last.getUTCDay()))

  const weeks: CalendarDay[][] = []
  for (const d = new Date(start); d <= end; d.setUTCDate(d.getUTCDate() + 1)) {
    if (d.getUTCDay() === 0) weeks.push([])
    weeks[weeks.length - 1].push({
      date: `${d.getUTCFullYear()}-${pad(d.getUTCMonth() + 1)}-${pad(d.getUTCDate())}`,
      day: d.getUTCDate(),
      inMonth: d.getUTCMonth() === m - 1,
      weekday: d.getUTCDay(),
    })
  }
  return weeks
}

export const WEEKDAY_LABELS = ['일', '월', '화', '수', '목', '금', '토'] as const
