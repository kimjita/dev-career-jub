import { httpApi } from './http'
import { createMockApi } from './mock'
import type { JobsApi } from './types'

/** VITE_API_MODE=mock 일 때만 목. 값이 없으면 실제 API를 쓴다. */
export const defaultApi: JobsApi =
  import.meta.env.VITE_API_MODE === 'mock' ? createMockApi() : httpApi
