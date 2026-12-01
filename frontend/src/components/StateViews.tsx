import type { ReactNode } from 'react'
import { ApiError } from '../api/error'

export function Loading({ label = '불러오는 중…' }: { label?: string }) {
  return (
    <p className="state" role="status">
      {label}
    </p>
  )
}

export function ErrorView({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  const message =
    error instanceof ApiError ? error.message : '서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.'
  return (
    <div className="state state-error" role="alert">
      <p>{message}</p>
      <button type="button" onClick={onRetry}>
        다시 시도
      </button>
    </div>
  )
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="state">
      <p>{title}</p>
      {children}
    </div>
  )
}
