import type { CareerType, JobSummary, KnownSource, Source } from '../api/types'

const SOURCE_NAMES: Record<KnownSource, string> = {
  WORK24: '고용24',
  SARAMIN: '사람인',
  ALIO: '공공기관(잡알리오)',
}

export const CAREER_NAMES: Record<CareerType, string> = {
  NEW: '신입',
  EXPERIENCED: '경력',
  ANY: '경력 무관',
}

/** 모르는 출처는 값을 그대로 보여 준다 */
export const sourceName = (source: Source) =>
  Object.hasOwn(SOURCE_NAMES, source) ? SOURCE_NAMES[source as KnownSource] : source

export function formatCareer({
  careerType,
  careerMinYears: min,
  careerMaxYears: max,
}: Pick<JobSummary, 'careerType' | 'careerMinYears' | 'careerMaxYears'>) {
  const label = CAREER_NAMES[careerType] ?? careerType
  if (careerType !== 'EXPERIENCED') return label
  if (min != null && max != null) return min === max ? `${label} ${min}년` : `${label} ${min}~${max}년`
  if (min != null) return `${label} ${min}년 이상`
  if (max != null) return `${label} ${max}년 이하`
  return label
}

/** ISO-8601 날짜·일시에서 날짜 부분만 쓴다 (시간대 변환으로 하루 밀리는 것 방지) */
export const formatDate = (iso: string) => iso.slice(0, 10).replaceAll('-', '.')

export const formatCloses = (iso: string | null) =>
  iso ? `${formatDate(iso)} 마감` : '상시 채용 / 채용 시 마감'

/** 외부에서 온 URL이므로 http(s)만 링크로 만든다 */
export function safeHttpUrl(value: string | null | undefined): string | null {
  if (!value) return null
  try {
    const url = new URL(value)
    return url.protocol === 'http:' || url.protocol === 'https:' ? url.href : null
  } catch {
    return null
  }
}
