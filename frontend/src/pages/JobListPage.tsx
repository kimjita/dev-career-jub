import { useEffect } from 'react'
import { useSearchParams } from 'react-router'
import { useApi } from '../api/context'
import type { Filters, JobQuery, SortOrder } from '../api/types'
import { FilterPanel } from '../components/FilterPanel'
import { JobCard } from '../components/JobCard'
import { Pagination } from '../components/Pagination'
import { SearchBar } from '../components/SearchBar'
import { Empty, ErrorView, Loading } from '../components/StateViews'
import { useAsync, type AsyncResult } from '../hooks/useAsync'
import { parseSearchParams, toSearchParams } from '../lib/searchParams'

export function JobListPage({ filters }: { filters: AsyncResult<Filters> }) {
  const api = useApi()
  const [params, setParams] = useSearchParams()
  const query = parseSearchParams(params)
  const search = toSearchParams(query).toString()

  const jobs = useAsync(search, (signal) => api.getJobs(query, signal))

  useEffect(() => {
    document.title = '개발자 채용 공고'
  }, [])

  /** 조건이 바뀌면 첫 페이지로 돌아간다 */
  function update(changes: Partial<JobQuery>) {
    setParams(toSearchParams({ ...query, page: 0, ...changes }))
  }

  /** 필터 조회도 실패했으면 함께 다시 시도해야 필터와 샘플 데이터 배너가 돌아온다 */
  function retryJobs() {
    jobs.retry()
    if (filters.state.status === 'error') filters.retry()
  }

  function goToPage(page: number) {
    update({ page })
    window.scrollTo(0, 0)
  }

  return (
    <>
      <SearchBar key={query.keyword ?? ''} keyword={query.keyword ?? ''} onSearch={(keyword) => update({ keyword })} />
      <div className="layout">
        <aside aria-label="필터">
          {filters.state.status === 'loading' && <Loading label="필터를 불러오는 중…" />}
          {filters.state.status === 'error' && (
            <ErrorView error={filters.state.error} onRetry={filters.retry} />
          )}
          {filters.state.status === 'success' && (
            <FilterPanel filters={filters.state.data} query={query} onChange={update} />
          )}
          <button type="button" disabled={search === ''} onClick={() => setParams({})}>
            조건 초기화
          </button>
        </aside>
        <section aria-label="검색 결과" aria-busy={jobs.state.status === 'loading'}>
          <div className="toolbar">
            <p aria-live="polite">
              {jobs.state.status === 'success' && `총 ${jobs.state.data.totalElements}건`}
            </p>
            <label>
              정렬
              <select value={query.sort} onChange={(event) => update({ sort: event.target.value as SortOrder })}>
                <option value="postedAt,desc">최신 등록순</option>
                <option value="closesAt,asc">마감 임박순</option>
              </select>
            </label>
          </div>
          {jobs.state.status === 'loading' && <Loading label="공고를 불러오는 중…" />}
          {jobs.state.status === 'error' && <ErrorView error={jobs.state.error} onRetry={retryJobs} />}
          {jobs.state.status === 'success' &&
            (jobs.state.data.content.length > 0 ? (
              <>
                <ul className="job-list">
                  {jobs.state.data.content.map((job) => (
                    <li key={job.id}>
                      <JobCard job={job} listSearch={search} />
                    </li>
                  ))}
                </ul>
                <Pagination page={query.page} totalPages={jobs.state.data.totalPages} onChange={goToPage} />
              </>
            ) : jobs.state.data.totalElements > 0 ? (
              <Empty title="이 페이지에는 공고가 없습니다.">
                <button type="button" onClick={() => goToPage(0)}>
                  첫 페이지로
                </button>
              </Empty>
            ) : (
              <Empty title="조건에 맞는 공고가 없습니다.">
                <p>검색어나 필터를 바꿔 보세요.</p>
              </Empty>
            ))}
        </section>
      </div>
    </>
  )
}
