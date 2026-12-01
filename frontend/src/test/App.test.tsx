import { act, cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation, useNavigate } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from '../App'
import { ApiContext } from '../api/context'
import { ApiError } from '../api/error'
import { createMockApi, MOCK_ERROR_KEYWORD } from '../api/mock'
import type { JobsApi } from '../api/types'

function Probe() {
  const location = useLocation()
  const navigate = useNavigate()
  return (
    <>
      <output data-testid="url">{location.pathname + location.search}</output>
      <button type="button" onClick={() => navigate(-1)}>뒤로</button>
    </>
  )
}

function renderAt(url: string, api: JobsApi = createMockApi(0)) {
  render(
    <ApiContext value={api}>
      <MemoryRouter initialEntries={[url]}>
        <App />
        <Probe />
      </MemoryRouter>
    </ApiContext>,
  )
  return userEvent.setup()
}

const url = () => new URL(screen.getByTestId('url').textContent ?? '', 'http://test')
const cards = () => screen.queryAllByRole('article')

describe('목록', () => {
  it('첫 페이지를 보여 주고 모든 카드에 출처를 표시한다', async () => {
    renderAt('/jobs')
    expect(await screen.findByText('총 42건')).toBeInTheDocument()
    expect(cards()).toHaveLength(10)
    for (const card of cards()) {
      expect(within(card).getByText(/^출처 (고용24|사람인|공공기관\(잡알리오\))$/)).toBeInTheDocument()
    }
  })

  it('URL의 조건을 화면에 복원하고 API에 그대로 넘긴다', async () => {
    const api = createMockApi(0)
    const getJobs = vi.spyOn(api, 'getJobs')
    renderAt(
      '/jobs?keyword=개발&jobCategory=BACKEND&careerType=EXPERIENCED&region=11&techStacks=Java,Spring+Boot&sort=closesAt,asc',
      api,
    )
    expect(await screen.findByRole('combobox', { name: '직무' })).toHaveValue('BACKEND')
    expect(screen.getByRole('searchbox', { name: '키워드' })).toHaveValue('개발')
    expect(screen.getByRole('combobox', { name: '경력' })).toHaveValue('EXPERIENCED')
    expect(screen.getByRole('combobox', { name: '지역' })).toHaveValue('11')
    expect(screen.getByRole('combobox', { name: '정렬' })).toHaveValue('closesAt,asc')
    expect(screen.getByRole('checkbox', { name: 'Java' })).toBeChecked()
    expect(screen.getByRole('checkbox', { name: 'Spring Boot' })).toBeChecked()
    expect(getJobs.mock.calls[0][0]).toMatchObject({
      keyword: '개발',
      jobCategory: 'BACKEND',
      careerType: 'EXPERIENCED',
      region: '11',
      techStacks: ['Java', 'Spring Boot'],
      sort: 'closesAt,asc',
      page: 0,
    })
  })

  it('필터를 바꾸면 URL에 반영하고 첫 페이지로 돌아가며, 뒤로 가면 복원한다', async () => {
    const user = renderAt('/jobs?page=3')
    await screen.findByText('총 42건')
    await user.selectOptions(await screen.findByRole('combobox', { name: '직무' }), 'DATA')
    expect(url().searchParams.get('jobCategory')).toBe('DATA')
    expect(url().searchParams.has('page')).toBe(false)
    expect(await screen.findByText('총 4건')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: '뒤로' }))
    expect(url().search).toBe('?page=3')
    expect(await screen.findByText('총 42건')).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: '직무' })).toHaveValue('')
  })

  it('기술 스택은 여러 개를 고를 수 있고 모두 포함한 공고만 남긴다', async () => {
    const user = renderAt('/jobs')
    await user.click(await screen.findByRole('checkbox', { name: 'React' }))
    await user.click(screen.getByRole('checkbox', { name: 'Node.js' }))
    expect(url().searchParams.get('techStacks')).toBe('React,Node.js')
    expect(await screen.findByText('총 3건')).toBeInTheDocument()
    await user.click(screen.getByRole('checkbox', { name: 'React' }))
    expect(url().searchParams.get('techStacks')).toBe('Node.js')
  })

  it('키워드를 검색하고 조건을 초기화한다', async () => {
    const user = renderAt('/jobs')
    await user.type(screen.getByRole('searchbox', { name: '키워드' }), ' 예시회사 01 {Enter}')
    expect(url().searchParams.get('keyword')).toBe('예시회사 01')
    expect(await screen.findByText('총 6건')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '조건 초기화' }))
    expect(url().search).toBe('')
    expect(screen.getByRole('searchbox', { name: '키워드' })).toHaveValue('')
  })

  it('페이지를 이동한다', async () => {
    const user = renderAt('/jobs')
    await user.click(await screen.findByRole('button', { name: '5' }))
    expect(url().searchParams.get('page')).toBe('5')
    expect(await screen.findByText('총 42건')).toBeInTheDocument()
    expect(cards()).toHaveLength(2)
    expect(screen.getByRole('button', { name: '다음' })).toBeDisabled()
  })

  it('결과가 없으면 안내한다', async () => {
    renderAt('/jobs?keyword=없는공고')
    expect(await screen.findByText('조건에 맞는 공고가 없습니다.')).toBeInTheDocument()
  })

  it('범위를 벗어난 페이지에서는 첫 페이지로 갈 수 있다', async () => {
    const user = renderAt('/jobs?page=99')
    await user.click(await screen.findByRole('button', { name: '첫 페이지로' }))
    expect(url().search).toBe('')
  })

  it('로딩 중임을 알린다', () => {
    renderAt('/jobs', createMockApi(10_000))
    expect(screen.getByText('공고를 불러오는 중…')).toBeInTheDocument()
  })

  it('에러를 보여 주고 다시 시도한다', async () => {
    const api = createMockApi(0)
    const getJobs = vi.spyOn(api, 'getJobs')
    const user = renderAt(`/jobs?keyword=${MOCK_ERROR_KEYWORD}`, api)
    expect(await screen.findByRole('alert')).toHaveTextContent('목 서버 오류입니다.')
    await user.click(screen.getByRole('button', { name: '다시 시도' }))
    await screen.findByRole('alert')
    expect(getJobs).toHaveBeenCalledTimes(2)
  })
})

describe('목록의 출처 표기', () => {
  it('사람인 공고 카드에만 표기한다', async () => {
    renderAt('/jobs')
    await screen.findByText('총 42건')
    for (const card of cards()) {
      const attribution = within(card).queryByRole('link', { name: 'Powered by 취업 사람인' })
      expect(attribution !== null).toBe(within(card).queryByText('출처 사람인') !== null)
    }
  })
})

describe('샘플 데이터 안내', () => {
  const withDemo = (demo: boolean | undefined) => {
    const api = createMockApi(0)
    const getFilters = api.getFilters
    api.getFilters = async () => ({ ...(await getFilters()), demo })
    return api
  }

  it.each(['/jobs', '/jobs/1'])('demo면 %s 상단에 보여 준다', async (path) => {
    renderAt(path, withDemo(true))
    expect(await screen.findByText('샘플 데이터입니다.')).toBeInTheDocument()
  })

  it.each([
    ['/jobs', 'getJobs'],
    ['/jobs/1', 'getJob'],
  ] as const)('서버가 돌아온 뒤 %s에서 다시 시도하면 배너도 돌아온다', async (path, method) => {
    const api = withDemo(true)
    const down = () => Promise.reject(new ApiError(502))
    const { getFilters } = api
    const original = api[method]
    api.getFilters = down
    api[method] = down
    const user = renderAt(path, api)
    await screen.findAllByRole('alert')
    api.getFilters = getFilters
    Object.assign(api, { [method]: original })
    // 결과 영역의 버튼 (목록 화면에서는 필터 영역 다음에 온다)
    await user.click(screen.getAllByRole('button', { name: '다시 시도' }).at(-1)!)
    expect(await screen.findByText('샘플 데이터입니다.')).toBeInTheDocument()
  })

  it.each([
    ['/jobs', '(가상) 예시회사 01'],
    ['/jobs/1', '(가상) 예시회사 01'],
  ])('%s에서 /filters만 실패하면 공고와 함께 경고를 보여 주고, 다시 시도로 확인한다', async (path, company) => {
    const api = withDemo(true)
    const { getFilters } = api
    api.getFilters = () => Promise.reject(new ApiError(500))
    const user = renderAt(path, api)
    expect((await screen.findAllByText(company))[0]).toBeInTheDocument()
    const banner = await screen.findByRole('note')
    await within(banner).findByRole('button', { name: '다시 시도' })
    expect(banner).toHaveTextContent('데이터 상태를 확인할 수 없습니다 — 샘플 데이터일 수 있습니다')
    api.getFilters = getFilters
    await user.click(within(banner).getByRole('button', { name: '다시 시도' }))
    expect(await screen.findByText('샘플 데이터입니다.')).toBeInTheDocument()
    expect(screen.queryByText(/데이터 상태를 확인/)).not.toBeInTheDocument()
  })

  describe('/filters 응답이 늦을 때', () => {
    beforeEach(() => {
      vi.useFakeTimers()
    })
    afterEach(() => {
      vi.useRealTimers()
    })
    const advance = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms))

    it.each(['/jobs', '/jobs/1'])('%s: 1초 전에는 조용하고, 이후 경고하며, 응답이 오면 바뀐다', async (path) => {
      for (const demo of [true, false]) {
        const api = createMockApi(0)
        const filters = await act(async () => {
          const pending = createMockApi(0).getFilters()
          await vi.advanceTimersByTimeAsync(0)
          return pending
        })
        let respond!: () => void
        api.getFilters = () =>
          new Promise((resolve) => {
            respond = () => resolve({ ...filters, demo })
          })
        renderAt(path, api)

        await advance(999)
        expect(screen.getAllByText('(가상) 예시회사 01')[0]).toBeInTheDocument()
        expect(screen.queryByRole('note')).not.toBeInTheDocument()
        await advance(1)
        expect(screen.getByRole('note')).toHaveTextContent('데이터 상태를 확인하는 중입니다')

        await act(async () => respond())
        expect(screen.queryByText(/데이터 상태를 확인/)).not.toBeInTheDocument()
        expect(screen.queryByText('샘플 데이터입니다.') !== null).toBe(demo)
        cleanup()
      }
    })

    it('1초 안에 응답하면 확인 중 경고를 한 번도 보여 주지 않는다', async () => {
      const api = createMockApi(500)
      const getFilters = api.getFilters
      api.getFilters = async (signal) => ({ ...(await getFilters(signal)), demo: false })
      renderAt('/jobs', api)
      await advance(500)
      expect(screen.getByRole('combobox', { name: '직무' })).toBeInTheDocument()
      await advance(1000)
      expect(screen.queryByRole('note')).not.toBeInTheDocument()
    })

    it('실패는 1초를 기다리지 않고 바로 경고한다', async () => {
      const api = createMockApi(0)
      api.getFilters = () => Promise.reject(new ApiError(500))
      renderAt('/jobs', api)
      await advance(0)
      expect(screen.getByRole('note')).toHaveTextContent('데이터 상태를 확인할 수 없습니다')
    })
  })

  it.each([false, undefined])('demo가 %s이면 보여 주지 않는다', async (demo) => {
    renderAt('/jobs', withDemo(demo))
    await screen.findByRole('combobox', { name: '직무' })
    expect(screen.queryByRole('note')).not.toBeInTheDocument()
  })
})

describe('상세', () => {
  it('본문·기술 스택·출처·원문 링크를 보여 준다', async () => {
    renderAt('/jobs/1')
    expect(await screen.findByRole('heading', { level: 1, name: '백엔드 개발자 (Java/Spring)' })).toBeInTheDocument()
    expect(screen.getByText(/\[주요 업무\]/)).toBeInTheDocument()
    expect(screen.getByRole('list', { name: '기술 스택' })).toHaveTextContent('Spring Boot')
    expect(screen.getByText('출처 고용24')).toBeInTheDocument()
    const link = screen.getByRole('link', { name: /고용24에서 원문 보기/ })
    expect(link).toHaveAttribute('href', 'https://www.work24.go.kr/')
    expect(link).toHaveAttribute('target', '_blank')
  })

  it('본문이 없으면 원문으로 안내하고 사람인 출처를 표기한다', async () => {
    renderAt('/jobs/2')
    expect(await screen.findByText('사람인에서 상세 본문이 제공되지 않았습니다.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /사람인에서 원문 보기/ })).toHaveAttribute('href', 'https://www.saramin.co.kr/')
    expect(screen.getByRole('link', { name: 'Powered by 취업 사람인' })).toHaveAttribute('href', 'https://www.saramin.co.kr')
  })

  it('잡알리오 공고는 본문의 줄바꿈을 살리고 빈 항목을 안내한다', async () => {
    renderAt('/jobs/3')
    expect(await screen.findByText('출처 공공기관(잡알리오)')).toBeInTheDocument()
    expect(screen.getByText(/\[주요 업무\]/).textContent).toContain('\n')
    expect(screen.getByText('급여').nextSibling).toHaveTextContent('정보 없음')
    expect(screen.getByRole('link', { name: /공공기관\(잡알리오\)에서 원문 보기/ })).toBeInTheDocument()
  })

  it('선택 항목이 모두 비어 있고 모르는 출처여도 보여 준다', async () => {
    const api = createMockApi(0)
    const job = await api.getJob('1')
    api.getJob = async () => ({
      ...job, source: 'NEW_SOURCE', jobCategory: null, region: null, closesAt: null,
      description: null, sourceUrl: null, employmentType: null, education: null, salaryText: null,
    })
    renderAt('/jobs/1', api)
    expect(await screen.findByText('출처 NEW_SOURCE')).toBeInTheDocument()
    expect(screen.getByText('상시 채용 / 채용 시 마감')).toBeInTheDocument()
    expect(screen.getByText('원문 링크를 제공할 수 없습니다.')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Powered by 취업 사람인' })).not.toBeInTheDocument()
  })

  it('http(s)가 아닌 원문 URL은 링크로 만들지 않는다', async () => {
    const api = createMockApi(0)
    const job = await api.getJob('1')
    api.getJob = async () => ({ ...job, sourceUrl: 'javascript:alert(1)' })
    renderAt('/jobs/1', api)
    expect(await screen.findByText('원문 링크를 제공할 수 없습니다.')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /원문 보기/ })).not.toBeInTheDocument()
  })

  it('목록에서 들어오면 검색 조건을 유지해 돌아간다', async () => {
    const user = renderAt('/jobs?jobCategory=DATA')
    await user.click((await screen.findAllByRole('link', { name: /데이터/ }))[0])
    await user.click(await screen.findByRole('link', { name: '← 목록으로' }))
    expect(url().pathname + url().search).toBe('/jobs?jobCategory=DATA')
  })

  it('잘못된 id(400)도 없는 공고로 안내한다', async () => {
    const api = createMockApi(0)
    api.getJob = async () => {
      throw new ApiError(400, { title: 'Bad Request', status: 400 })
    }
    renderAt('/jobs/abc', api)
    expect(await screen.findByText('공고를 찾을 수 없습니다.')).toBeInTheDocument()
  })

  it('없는 공고는 안내한다', async () => {
    renderAt('/jobs/999')
    expect(await screen.findByText('공고를 찾을 수 없습니다.')).toBeInTheDocument()
  })
})
