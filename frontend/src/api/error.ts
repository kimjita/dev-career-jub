import type { ProblemDetail } from './types'

export class ApiError extends Error {
  readonly status: number
  readonly problem: ProblemDetail

  constructor(status: number, problem: ProblemDetail = {}) {
    // 서버가 꺼져 있으면 프록시가 본문 없는 5xx를 돌려준다
    const fallback =
      status >= 500
        ? `서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요. (HTTP ${status})`
        : `요청이 실패했습니다 (HTTP ${status})`
    super(problem.detail ?? problem.title ?? fallback)
    this.name = 'ApiError'
    this.status = status
    this.problem = problem
  }
}
