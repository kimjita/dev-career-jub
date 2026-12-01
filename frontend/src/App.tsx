import { Link, Navigate, Route, Routes } from 'react-router'
import { useApi } from './api/context'
import { DataModeBanner } from './components/DataModeBanner'
import { Empty } from './components/StateViews'
import { useAsync } from './hooks/useAsync'
import { JobDetailPage } from './pages/JobDetailPage'
import { JobListPage } from './pages/JobListPage'

export default function App() {
  const api = useApi()
  const filters = useAsync('filters', (signal) => api.getFilters(signal))

  return (
    <>
      <DataModeBanner filters={filters} />
      <header>
        <Link to="/jobs">개발자 채용 공고</Link>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Navigate to="/jobs" replace />} />
          <Route path="/jobs" element={<JobListPage filters={filters} />} />
          <Route path="/jobs/:id" element={<JobDetailPage filters={filters} />} />
          <Route path="*" element={<Empty title="페이지를 찾을 수 없습니다." />} />
        </Routes>
      </main>
    </>
  )
}
