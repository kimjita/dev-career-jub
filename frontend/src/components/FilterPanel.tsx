import type { CareerType, Filters, JobQuery } from '../api/types'
import { CAREER_NAMES } from '../lib/format'

export function FilterPanel({
  filters,
  query,
  onChange,
}: {
  filters: Filters
  query: JobQuery
  onChange: (changes: Partial<JobQuery>) => void
}) {
  // URL에 있지만 옵션에 없는 기술도 보여야 해제할 수 있다
  const techStacks = [...new Set([...filters.techStacks, ...query.techStacks])]

  function toggleTech(tech: string, checked: boolean) {
    onChange({
      techStacks: checked
        ? [...query.techStacks, tech]
        : query.techStacks.filter((value) => value !== tech),
    })
  }

  return (
    <div className="filters">
      <label>
        직무
        <select
          value={query.jobCategory ?? ''}
          onChange={(event) => onChange({ jobCategory: event.target.value || undefined })}
        >
          <option value="">전체</option>
          {filters.jobCategories.map(({ code, name }) => (
            <option key={code} value={code}>
              {name}
            </option>
          ))}
        </select>
      </label>
      <label>
        경력
        <select
          value={query.careerType ?? ''}
          onChange={(event) =>
            onChange({ careerType: (event.target.value || undefined) as CareerType | undefined })
          }
        >
          <option value="">전체</option>
          {filters.careerTypes.map((type) => (
            <option key={type} value={type}>
              {CAREER_NAMES[type] ?? type}
            </option>
          ))}
        </select>
      </label>
      <label>
        지역
        <select
          value={query.region ?? ''}
          onChange={(event) => onChange({ region: event.target.value || undefined })}
        >
          <option value="">전체</option>
          {filters.regions.map((parent) =>
            parent.children?.length ? (
              <optgroup key={parent.code} label={parent.name}>
                <option value={parent.code}>{parent.name} 전체</option>
                {parent.children.map((child) => (
                  <option key={child.code} value={child.code}>
                    {parent.name} {child.name}
                  </option>
                ))}
              </optgroup>
            ) : (
              <option key={parent.code} value={parent.code}>
                {parent.name}
              </option>
            ),
          )}
        </select>
      </label>
      <fieldset>
        <legend>
          기술 스택 (모두 포함)
          {query.techStacks.length > 0 && ` · ${query.techStacks.length}개 선택`}
        </legend>
        {/* 항목이 많아 목록 안에서 스크롤한다 */}
        <div className="tech-list">
          {techStacks.map((tech) => (
            <label key={tech} className="check">
              <input
                type="checkbox"
                checked={query.techStacks.includes(tech)}
                onChange={(event) => toggleTech(tech, event.target.checked)}
              />
              {tech}
            </label>
          ))}
        </div>
      </fieldset>
    </div>
  )
}
