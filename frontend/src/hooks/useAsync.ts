import { useCallback, useEffect, useState } from 'react'

export type AsyncState<T> =
  | { status: 'loading' }
  | { status: 'error'; error: unknown }
  | { status: 'success'; data: T }

export interface AsyncResult<T> {
  state: AsyncState<T>
  retry: () => void
}

/**
 * key가 바뀔 때마다 다시 불러온다. 이전 요청은 취소하고 늦게 온 응답은 버린다.
 */
export function useAsync<T>(
  key: string,
  load: (signal: AbortSignal) => Promise<T>,
): AsyncResult<T> {
  const [attempt, setAttempt] = useState(0)
  const requestKey = `${attempt}:${key}`
  const [result, setResult] = useState<{ key: string; state: AsyncState<T> }>()

  useEffect(() => {
    const controller = new AbortController()
    const settle = (state: AsyncState<T>) => {
      if (!controller.signal.aborted) setResult({ key: requestKey, state })
    }
    load(controller.signal).then(
      (data) => settle({ status: 'success', data }),
      (error: unknown) => settle({ status: 'error', error }),
    )
    return () => controller.abort()
    // load는 렌더마다 새로 만들어지므로 requestKey로만 재실행한다
    // oxlint-disable-next-line react/exhaustive-deps
  }, [requestKey])

  const retry = useCallback(() => setAttempt((value) => value + 1), [])
  const state: AsyncState<T> =
    result?.key === requestKey ? result.state : { status: 'loading' }
  return { state, retry }
}
