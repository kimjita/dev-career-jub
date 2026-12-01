import type { Source } from '../api/types'
import { sourceName } from '../lib/format'

export function SourceBadge({ source }: { source: Source }) {
  return <span className={`source source-${source.toLowerCase()}`}>출처 {sourceName(source)}</span>
}

/** 사람인 API 이용 조건의 출처 표기 */
export function SaraminAttribution({ source }: { source: Source }) {
  if (source !== 'SARAMIN') return null
  return (
    <p className="attribution">
      <a href="https://www.saramin.co.kr" target="_blank" rel="noopener noreferrer">
        Powered by 취업 사람인
      </a>
    </p>
  )
}

export function TechTags({ techStacks }: { techStacks: string[] }) {
  if (techStacks.length === 0) return null
  return (
    <ul className="tags" aria-label="기술 스택">
      {techStacks.map((tech) => (
        <li key={tech}>{tech}</li>
      ))}
    </ul>
  )
}
