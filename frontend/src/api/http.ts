import { ApiError } from './error'
import type { JobQuery, JobsApi, ProblemDetail } from './types'

const BASE = '/api/v1'

export function toApiParams(query: JobQuery): URLSearchParams {
  const params = new URLSearchParams()
  if (query.keyword) params.set('keyword', query.keyword)
  if (query.jobCategory) params.set('jobCategory', query.jobCategory)
  if (query.careerType) params.set('careerType', query.careerType)
  if (query.region) params.set('region', query.region)
  if (query.techStacks.length > 0) params.set('techStacks', query.techStacks.join(','))
  params.set('page', String(query.page))
  params.set('size', String(query.size))
  params.set('sort', query.sort)
  return params
}

async function request<T>(path: string, signal?: AbortSignal): Promise<T> {
  const response = await fetch(`${BASE}${path}`, {
    signal,
    headers: { Accept: 'application/json, application/problem+json' },
  })
  if (!response.ok) {
    // 프록시 오류 등은 ProblemDetail이 아닐 수 있다
    const problem: ProblemDetail | null = await response.json().catch(() => null)
    throw new ApiError(response.status, problem ?? {})
  }
  return (await response.json()) as T
}

export const httpApi: JobsApi = {
  getJobs: (query, signal) => request(`/jobs?${toApiParams(query)}`, signal),
  getJob: (id, signal) => request(`/jobs/${encodeURIComponent(id)}`, signal),
  getFilters: (signal) => request('/filters', signal),
}
