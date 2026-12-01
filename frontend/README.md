# frontend

개발자 채용 공고 목록·상세 화면 (React + Vite + TypeScript). Node 22.22.2+ 필요.

```bash
npm install
npm run dev       # 목 데이터 (http://localhost:5173/jobs)
npm run dev:api   # 실제 API: /api → http://localhost:8080 프록시
npm run build     # 프로덕션 빌드는 실제 API 사용
npm run lint
npm test
```

- 데이터 모드: `VITE_API_MODE=mock`일 때만 목 (`.env.development`). 개인 설정은 `.env.development.local`.
- 목 모드에서 `__error__`를 검색하면 에러 화면을 볼 수 있다.
- 구조: `src/api`(계약 타입, HTTP·목 구현), `src/pages`, `src/components`, `src/lib`(URL 쿼리·표시 형식).
- 화면 URL의 `page`는 1부터, API의 `page`는 0부터.
- 프로덕션 배포 시 `/jobs/*` 새로고침을 위해 SPA fallback(index.html)과 `/api` 라우팅이 필요하다.
