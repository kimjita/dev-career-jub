import { useEffect } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { useApi } from '../api/context'
import { ApiError } from '../api/error'
import type { Filters, JobDetail } from '../api/types'
import { SaraminAttribution, SourceBadge, TechTags } from '../components/JobMeta'
import { Empty, ErrorView, Loading } from '../components/StateViews'
import { useAsync, type AsyncResult } from '../hooks/useAsync'
import { formatCareer, formatCloses, formatDate, safeHttpUrl, sourceName } from '../lib/format'

export function JobDetailPage({ filters }: { filters: AsyncResult<Filters> }) {
  const api = useApi()
  const { id = '' } = useParams()
  const location = useLocation()
  // 목록에서 들어온 경우 검색 조건을 유지해 돌아간다
  const listSearch = (location.state as { listSearch?: string } | null)?.listSearch
  const backTo = { pathname: '/jobs', search: listSearch ? `?${listSearch}` : '' }
  const { state, retry } = useAsync(id, (signal) => api.getJob(id, signal))

  useEffect(() => {
    window.scrollTo(0, 0)
  }, [id])

  /** 샘플 데이터 배너가 필터 응답에 달려 있어 그것도 실패했으면 함께 다시 시도한다 */
  function retryAll() {
    retry()
    if (filters.state.status === 'error') filters.retry()
  }

  return (
    <>
      <p>
        <Link to={backTo}>← 목록으로</Link>
      </p>
      {state.status === 'loading' && <Loading label="공고를 불러오는 중…" />}
      {state.status === 'error' &&
        (isMissing(state.error) ? (
          <Empty title="공고를 찾을 수 없습니다." />
        ) : (
          <ErrorView error={state.error} onRetry={retryAll} />
        ))}
      {state.status === 'success' && <JobArticle job={state.data} />}
    </>
  )
}

/** 숫자가 아닌 id 같은 잘못된 주소(400)도 없는 공고로 안내한다 */
const isMissing = (error: unknown) =>
  error instanceof ApiError && (error.status === 404 || error.status === 400)

function JobArticle({ job }: { job: JobDetail }) {
  const url = safeHttpUrl(job.sourceUrl)
  const source = sourceName(job.source)

  useEffect(() => {
    document.title = `${job.title} - ${job.companyName}`
  }, [job.title, job.companyName])

  const facts: [string, string | null | undefined][] = [
    ['직무', job.jobCategory?.name],
    ['지역', job.region?.name],
    ['경력', formatCareer(job)],
    ['고용형태', job.employmentType],
    ['학력', job.education],
    ['급여', job.salaryText],
    ['등록일', formatDate(job.postedAt)],
    ['마감', formatCloses(job.closesAt)],
    ['출처', source],
  ]

  return (
    <article className="detail">
      <SourceBadge source={job.source} />
      {job.status === 'CLOSED' && <strong className="closed">마감된 공고</strong>}
      <h1>{job.title}</h1>
      <p className="company">{job.companyName}</p>
      <dl>
        {facts.map(([label, value]) => (
          <div key={label}>
            <dt>{label}</dt>
            <dd>{value || '정보 없음'}</dd>
          </div>
        ))}
      </dl>
      <TechTags techStacks={job.techStacks} />
      <h2>상세 내용</h2>
      {job.description?.trim() ? (
        <>
          <p className="description">{job.description}</p>
          <p>
            <OriginalLink url={url} source={source} />
          </p>
        </>
      ) : (
        <div className="no-description">
          <p>{source}에서 상세 본문이 제공되지 않았습니다.</p>
          {url && <p>자세한 내용은 원문에서 확인해 주세요.</p>}
          <p>
            <OriginalLink url={url} source={source} prominent />
          </p>
        </div>
      )}
      <SaraminAttribution source={job.source} />
    </article>
  )
}

function OriginalLink({ url, source, prominent }: { url: string | null; source: string; prominent?: boolean }) {
  if (!url) return '원문 링크를 제공할 수 없습니다.'
  return (
    <a
      className={prominent ? 'original original-prominent' : 'original'}
      href={url}
      target="_blank"
      rel="noopener noreferrer"
    >
      {source}에서 원문 보기 ↗
    </a>
  )
}
