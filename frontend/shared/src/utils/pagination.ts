/**
 * 페이지 번호 버튼에 보여줄 번호 목록. 현재 페이지가 가운데 오도록 최대 size개를 고른다.
 * 예) pageWindow(7, 20) → [5, 6, 7, 8, 9]
 */
export function pageWindow(current: number, totalPages: number, size = 5): number[] {
  if (totalPages <= 0) return []
  const count = Math.min(size, totalPages)
  const page = Math.min(Math.max(current, 1), totalPages)
  let start = page - Math.floor(count / 2)
  start = Math.max(1, Math.min(start, totalPages - count + 1))
  return Array.from({ length: count }, (_, i) => start + i)
}
