const WINDOW = 5

/** page는 0부터 */
export function Pagination({
  page,
  totalPages,
  onChange,
}: {
  page: number
  totalPages: number
  onChange: (page: number) => void
}) {
  if (totalPages <= 1) return null
  const start = Math.max(0, Math.min(page - Math.floor(WINDOW / 2), totalPages - WINDOW))
  const pages = Array.from({ length: Math.min(WINDOW, totalPages) }, (_, index) => start + index)
  return (
    <nav className="pagination" aria-label="페이지">
      <button type="button" disabled={page <= 0} onClick={() => onChange(page - 1)}>
        이전
      </button>
      {pages.map((value) => (
        <button
          key={value}
          type="button"
          aria-current={value === page ? 'page' : undefined}
          onClick={() => onChange(value)}
        >
          {value + 1}
        </button>
      ))}
      <button type="button" disabled={page >= totalPages - 1} onClick={() => onChange(page + 1)}>
        다음
      </button>
    </nav>
  )
}
