import { Link, Navigate, Route, Routes } from 'react-router'
import { Empty } from './components/StateViews'
import { JobDetailPage } from './pages/JobDetailPage'
import { JobListPage } from './pages/JobListPage'

export default function App() {
  return (
    <>
      <header>
        <Link to="/jobs">개발자 채용 공고</Link>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Navigate to="/jobs" replace />} />
          <Route path="/jobs" element={<JobListPage />} />
          <Route path="/jobs/:id" element={<JobDetailPage />} />
          <Route path="*" element={<Empty title="페이지를 찾을 수 없습니다." />} />
        </Routes>
      </main>
    </>
  )
}
