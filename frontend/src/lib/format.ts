// 형식 변환 — 프로젝트 구성 또는 공통 기능을 담당하는 파일이다.
const pad = (n: number) => String(n).padStart(2, '0')

/** 2026-11-13 */
// 형식 변환 Date 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function formatDate(iso: string): string {
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** 2026-11-13 17:05 */
// 형식 변환 Date Time 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function formatDateTime(iso: string): string {
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  return `${formatDate(iso)} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

/** 11-13 17:05 */
// 형식 변환 Short 함수: 관련 처리 흐름을 하나의 호출 단위로 분리한다.
export function formatShort(iso: string): string {
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  return `${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}
