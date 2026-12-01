import type { FormEvent } from 'react'

/** 입력값은 제출할 때만 반영한다. URL이 바뀌면 부모가 key로 다시 만든다. */
export function SearchBar({
  keyword,
  onSearch,
}: {
  keyword: string
  onSearch: (keyword: string | undefined) => void
}) {
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const value = new FormData(event.currentTarget).get('keyword')
    onSearch(String(value ?? '').trim() || undefined)
  }
  return (
    <form className="search" role="search" onSubmit={submit}>
      <input
        type="search"
        name="keyword"
        defaultValue={keyword}
        placeholder="공고 제목, 회사명"
        aria-label="키워드"
      />
      <button type="submit">검색</button>
    </form>
  )
}
