export type KnownSource = 'WORK24' | 'SARAMIN' | 'ALIO'
/** 출처가 늘어날 수 있어 모르는 값도 받는다 */
export type Source = KnownSource | (string & {})
export type CareerType = 'NEW' | 'EXPERIENCED' | 'ANY'
export type JobStatus = 'OPEN' | 'CLOSED'
export type SortOrder = 'postedAt,desc' | 'closesAt,asc'

export interface CodeName {
  code: string
  name: string
}

export interface Region extends CodeName {
  children?: Region[]
}

export interface JobSummary {
  id: number
  source: Source
  title: string
  companyName: string
  jobCategory: CodeName | null
  region: CodeName | null
  careerType: CareerType
  careerMinYears: number | null
  careerMaxYears: number | null
  techStacks: string[]
  postedAt: string
  closesAt: string | null
}

export interface JobDetail extends JobSummary {
  employmentType: string | null
  education: string | null
  salaryText: string | null
  description: string | null
  sourceUrl: string | null
  status: JobStatus
}

export interface JobPage {
  content: JobSummary[]
  /** 0부터 시작 */
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface Filters {
  /** 서버가 샘플 데이터로 동작 중이면 true */
  demo?: boolean
  jobCategories: CodeName[]
  regions: Region[]
  careerTypes: CareerType[]
  techStacks: string[]
}

export interface JobQuery {
  keyword?: string
  jobCategory?: string
  careerType?: CareerType
  region?: string
  /** 모두 만족(AND) */
  techStacks: string[]
  /** 0부터 시작 */
  page: number
  size: number
  sort: SortOrder
}

/** RFC 9457 */
export interface ProblemDetail {
  type?: string
  title?: string
  status?: number
  detail?: string
  instance?: string
}

export interface JobsApi {
  getJobs(query: JobQuery, signal?: AbortSignal): Promise<JobPage>
  getJob(id: string, signal?: AbortSignal): Promise<JobDetail>
  getFilters(signal?: AbortSignal): Promise<Filters>
}
