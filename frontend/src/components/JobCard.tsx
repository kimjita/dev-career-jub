import { Link } from 'react-router'
import type { JobSummary } from '../api/types'
import { formatCareer, formatCloses, formatDate } from '../lib/format'
import { SaraminAttribution, SourceBadge, TechTags } from './JobMeta'

export function JobCard({ job, listSearch }: { job: JobSummary; listSearch: string }) {
  return (
    <article className="card">
      <SourceBadge source={job.source} />
      <h2>
        <Link to={`/jobs/${job.id}`} state={{ listSearch }}>
          {job.title}
        </Link>
      </h2>
      <p className="company">{job.companyName}</p>
      <p className="meta">
        {[job.jobCategory?.name, job.region?.name, formatCareer(job)].filter(Boolean).join(' · ')}
      </p>
      <TechTags techStacks={job.techStacks} />
      <p className="dates">
        {formatDate(job.postedAt)} 등록 · {formatCloses(job.closesAt)}
      </p>
      <SaraminAttribution source={job.source} />
    </article>
  )
}
