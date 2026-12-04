/** 화면 표시용 날짜·시간 형식. API 는 날짜 'YYYY-MM-DD', 일시 ISO-8601 을 쓴다. */

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

function parseDate(date: string): Date {
  const [y, m, d] = date.slice(0, 10).split('-').map(Number)
  return new Date(y, m - 1, d)
}

/** '2026-12-04' → '2026년 12월 4일 (금)' */
export function formatDateLong(date: string): string {
  const d = parseDate(date)
  return `${d.getFullYear()}년 ${d.getMonth() + 1}월 ${d.getDate()}일 (${WEEKDAYS[d.getDay()]})`
}

/** '2026-12-04' 또는 ISO 일시 → '2026.12.04' */
export function formatDate(value: string | null | undefined): string {
  if (!value) return '-'
  return value.slice(0, 10).replaceAll('-', '.')
}

/** ISO 일시 → '2026.12.04 14:05' */
export function formatDateTime(value: string | null | undefined): string {
  if (!value) return '-'
  const [date, time = ''] = value.split('T')
  return `${date.replaceAll('-', '.')} ${time.slice(0, 5)}`.trim()
}

/** '12-04' 처럼 짧은 월·일 */
export function formatMonthDay(date: string): string {
  const d = parseDate(date)
  return `${d.getMonth() + 1}/${d.getDate()} (${WEEKDAYS[d.getDay()]})`
}

/** datetime-local 입력값(YYYY-MM-DDTHH:mm) ↔ API 값 */
export function toDateTimeInput(value: string | null | undefined): string {
  return value ? value.slice(0, 16) : ''
}

export function fromDateTimeInput(value: string): string | null {
  return value ? `${value}:00` : null
}

export const QUESTION_SET_LABEL: Record<string, string> = { CHECK: '기초 확인', BASIC: '기본', ADVANCED: '심화' }
