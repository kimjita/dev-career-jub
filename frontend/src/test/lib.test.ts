import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/error'
import { httpApi } from '../api/http'
import { searchMockJobs } from '../api/mock'
import { formatCareer, safeHttpUrl, sourceName } from '../lib/format'
import { parseSearchParams, toSearchParams } from '../lib/searchParams'

describe('URL 쿼리', () => {
  const parse = (search: string) => parseSearchParams(new URLSearchParams(search))

  it('왕복해도 조건이 유지된다', () => {
    const query = parse('keyword=java&careerType=NEW&techStacks=C%23,C%2B%2B&page=2&sort=closesAt,asc')
    expect(query).toMatchObject({ page: 1, techStacks: ['C#', 'C++'] })
    expect(parseSearchParams(toSearchParams(query))).toEqual(query)
  })

  it('잘못된 값은 기본값으로 바꾼다', () => {
    expect(parse('careerType=X&sort=id,asc&page=-3&techStacks=,')).toMatchObject({
      careerType: undefined,
      sort: 'postedAt,desc',
      page: 0,
      techStacks: [],
    })
    expect(toSearchParams(parse('page=abc')).toString()).toBe('')
  })
})

describe('목 검색', () => {
  it.each([
    ['NEW', ['ANY', 'NEW']],
    ['EXPERIENCED', ['ANY', 'EXPERIENCED']],
    ['ANY', ['ANY']],
  ] as const)('경력 %s 검색 결과', (careerType, expected) => {
    const { content } = searchMockJobs({ careerType, techStacks: [], page: 0, size: 100, sort: 'postedAt,desc' })
    expect([...new Set(content.map((job) => job.careerType))].sort()).toEqual(expected)
  })
})

describe('HTTP API', () => {
  afterEach(() => vi.unstubAllGlobals())
  const query = parseSearchParams(new URLSearchParams('techStacks=Java,React&page=3'))

  it('계약대로 요청한다', async () => {
    const fetch = vi.fn().mockResolvedValue(Response.json({ content: [] }))
    vi.stubGlobal('fetch', fetch)
    await httpApi.getJobs(query)
    const requested = new URL(fetch.mock.calls[0][0], 'http://test')
    expect(requested.pathname).toBe('/api/v1/jobs')
    expect(Object.fromEntries(requested.searchParams)).toEqual({
      techStacks: 'Java,React',
      page: '2',
      size: '10',
      sort: 'postedAt,desc',
    })
  })

  it('ProblemDetail을 ApiError로 바꾼다', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      Response.json({ title: 'Bad Request', detail: '잘못된 정렬입니다.' }, { status: 400 }),
    ))
    await expect(httpApi.getJobs(query)).rejects.toMatchObject({ status: 400, message: '잘못된 정렬입니다.' })
  })

  it('본문이 JSON이 아니어도 ApiError를 던진다', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('Bad Gateway', { status: 502 })))
    await expect(httpApi.getFilters()).rejects.toBeInstanceOf(ApiError)
  })

  it('본문 없는 5xx는 서버 연결 실패로 안내한다', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('', { status: 502 })))
    await expect(httpApi.getFilters()).rejects.toThrow('서버에 연결할 수 없습니다')
  })
})

describe('표시 형식', () => {
  it('경력 구간', () => {
    const career = (careerMinYears: number | null, careerMaxYears: number | null) =>
      formatCareer({ careerType: 'EXPERIENCED', careerMinYears, careerMaxYears })
    expect(career(3, 7)).toBe('경력 3~7년')
    expect(career(5, null)).toBe('경력 5년 이상')
    expect(career(null, null)).toBe('경력')
  })

  it('모르는 출처는 그대로 보여 준다', () => {
    expect(sourceName('SARAMIN')).toBe('사람인')
    expect(sourceName('ALIO')).toBe('공공기관(잡알리오)')
    expect(sourceName('NEW_SOURCE')).toBe('NEW_SOURCE')
    expect(sourceName('toString')).toBe('toString')
  })

  it('안전한 URL만 허용한다', () => {
    expect(safeHttpUrl('https://example.com/a')).toBe('https://example.com/a')
    expect(safeHttpUrl('data:text/html,x')).toBeNull()
    expect(safeHttpUrl('/relative')).toBeNull()
  })
})
