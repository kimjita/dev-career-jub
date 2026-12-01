import { ApiError } from './error'
import { mockFilters, mockJobs } from './mockData'
import type { CareerType, JobDetail, JobQuery, JobsApi, JobSummary } from './types'

/** 목 모드에서 에러 화면을 확인하려면 이 키워드로 검색한다 */
export const MOCK_ERROR_KEYWORD = '__error__'

function delay(ms: number, signal?: AbortSignal) {
  return new Promise<void>((resolve, reject) => {
    if (signal?.aborted) return reject(signal.reason)
    const timer = setTimeout(resolve, ms)
    signal?.addEventListener('abort', () => {
      clearTimeout(timer)
      reject(signal.reason)
    })
  })
}

function regionCodes(code: string): string[] {
  const parent = mockFilters.regions.find((region) => region.code === code)
  return [code, ...(parent?.children?.map((child) => child.code) ?? [])]
}

/** 서버 규칙: 신입·경력 검색에는 경력 무관 공고도 포함한다 */
function matchesCareer(job: CareerType, wanted: CareerType) {
  return job === wanted || job === 'ANY'
}

function toSummary(job: JobDetail): JobSummary {
  const {
    employmentType: _employmentType,
    education: _education,
    salaryText: _salaryText,
    description: _description,
    sourceUrl: _sourceUrl,
    status: _status,
    ...summary
  } = job
  return summary
}

export function searchMockJobs(query: JobQuery) {
  const keyword = query.keyword?.toLowerCase()
  const regions = query.region ? regionCodes(query.region) : null
  const matched = mockJobs.filter(
    (job) =>
      job.status === 'OPEN' &&
      (!keyword || `${job.title} ${job.companyName}`.toLowerCase().includes(keyword)) &&
      (!query.jobCategory || job.jobCategory?.code === query.jobCategory) &&
      (!query.careerType || matchesCareer(job.careerType, query.careerType)) &&
      (!regions || (job.region !== null && regions.includes(job.region.code))) &&
      query.techStacks.every((tech) => job.techStacks.includes(tech)),
  )
  matched.sort((a, b) =>
    query.sort === 'closesAt,asc'
      ? // 상시채용(null)은 마감 임박순에서 맨 뒤
        (a.closesAt ?? '9999').localeCompare(b.closesAt ?? '9999') || a.id - b.id
      : b.postedAt.localeCompare(a.postedAt) || a.id - b.id,
  )
  const start = query.page * query.size
  return {
    content: matched.slice(start, start + query.size).map(toSummary),
    page: query.page,
    size: query.size,
    totalElements: matched.length,
    totalPages: Math.ceil(matched.length / query.size),
  }
}

export function createMockApi(latencyMs = 300): JobsApi {
  return {
    async getJobs(query, signal) {
      await delay(latencyMs, signal)
      if (query.keyword === MOCK_ERROR_KEYWORD) {
        throw new ApiError(500, { title: 'Internal Server Error', status: 500, detail: '목 서버 오류입니다.' })
      }
      return searchMockJobs(query)
    },
    async getJob(id, signal) {
      await delay(latencyMs, signal)
      const job = mockJobs.find((candidate) => String(candidate.id) === id)
      if (!job) {
        throw new ApiError(404, { title: 'Not Found', status: 404, detail: '공고를 찾을 수 없습니다.' })
      }
      return job
    },
    async getFilters(signal) {
      await delay(latencyMs, signal)
      return mockFilters
    },
  }
}
