import { useEffect, useState } from 'react'
import type { Filters } from '../api/types'
import type { AsyncResult } from '../hooks/useAsync'

/** 정상 로딩에서 경고가 깜빡이지 않도록 이 시간 안에 응답이 없을 때만 알린다 */
export const CHECKING_DELAY_MS = 1000

/**
 * 샘플 데이터 여부는 /filters 응답으로만 알 수 있다.
 * 조회에 실패하면 바로, 응답이 늦어지면 잠시 뒤에 경고한다.
 */
export function DataModeBanner({ filters: { state, retry } }: { filters: AsyncResult<Filters> }) {
  if (state.status === 'success') {
    return state.data.demo === true ? (
      <div className="banner" role="note">
        <strong>샘플 데이터입니다.</strong> 실제 채용 공고가 아닙니다.
      </div>
    ) : null
  }
  if (state.status === 'loading') return <SlowCheckBanner />
  return (
    <div className="banner" role="note">
      <strong>데이터 상태를 확인할 수 없습니다</strong> — 샘플 데이터일 수 있습니다{' '}
      <button type="button" onClick={retry}>
        다시 시도
      </button>
    </div>
  )
}

/** 로딩 중에만 마운트되므로 타이머는 요청마다 새로 시작한다 */
function SlowCheckBanner() {
  const [slow, setSlow] = useState(false)
  useEffect(() => {
    const timer = setTimeout(() => setSlow(true), CHECKING_DELAY_MS)
    return () => clearTimeout(timer)
  }, [])
  return slow ? (
    <div className="banner" role="note">
      데이터 상태를 확인하는 중입니다 — 샘플 데이터일 수 있습니다
    </div>
  ) : null
}
