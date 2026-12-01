import type { CareerType, JobQuery, SortOrder } from '../api/types'

export const PAGE_SIZE = 10
export const DEFAULT_SORT: SortOrder = 'postedAt,desc'

const CAREER_TYPES: readonly string[] = ['NEW', 'EXPERIENCED', 'ANY']
const SORTS: readonly string[] = ['postedAt,desc', 'closesAt,asc']

/** 화면 URL → 조회 조건. URL의 page는 1부터, 조건의 page는 0부터. 잘못된 값은 버린다. */
export function parseSearchParams(params: URLSearchParams): JobQuery {
  const text = (name: string) => params.get(name)?.trim() || undefined
  const careerType = params.get('careerType') ?? ''
  const sort = params.get('sort') ?? ''
  const page = Number(params.get('page') ?? '1')
  const techStacks = (params.get('techStacks') ?? '')
    .split(',')
    .map((value) => value.trim())
    .filter(Boolean)
  return {
    keyword: text('keyword'),
    jobCategory: text('jobCategory'),
    careerType: CAREER_TYPES.includes(careerType) ? (careerType as CareerType) : undefined,
    region: text('region'),
    techStacks: [...new Set(techStacks)],
    page: Number.isSafeInteger(page) && page > 0 ? page - 1 : 0,
    size: PAGE_SIZE,
    sort: SORTS.includes(sort) ? (sort as SortOrder) : DEFAULT_SORT,
  }
}

/** 조회 조건 → 화면 URL. 기본값은 URL에 넣지 않는다. */
export function toSearchParams(query: JobQuery): URLSearchParams {
  const params = new URLSearchParams()
  if (query.keyword) params.set('keyword', query.keyword)
  if (query.jobCategory) params.set('jobCategory', query.jobCategory)
  if (query.careerType) params.set('careerType', query.careerType)
  if (query.region) params.set('region', query.region)
  if (query.techStacks.length > 0) params.set('techStacks', query.techStacks.join(','))
  if (query.sort !== DEFAULT_SORT) params.set('sort', query.sort)
  if (query.page > 0) params.set('page', String(query.page + 1))
  return params
}
