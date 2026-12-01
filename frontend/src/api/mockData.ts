import type { CareerType, CodeName, Filters, JobDetail, KnownSource } from './types'

// 화면 개발용 가짜 데이터. 회사·공고·코드는 모두 지어낸 것이며 실제 코드 체계는 서버가 정한다.

const category = {
  backend: { code: 'BACKEND', name: '백엔드' },
  frontend: { code: 'FRONTEND', name: '프론트엔드' },
  mobile: { code: 'MOBILE', name: '모바일' },
  data: { code: 'DATA', name: '데이터' },
  devops: { code: 'DEVOPS', name: 'DevOps' },
  it: { code: 'IT', name: '정보통신' },
} satisfies Record<string, CodeName>

export const mockFilters: Filters = {
  demo: true,
  jobCategories: Object.values(category),
  regions: [
    {
      code: '11',
      name: '서울',
      children: [
        { code: '11680', name: '강남구' },
        { code: '11440', name: '마포구' },
        { code: '11560', name: '영등포구' },
      ],
    },
    {
      code: '41',
      name: '경기',
      children: [
        { code: '41135', name: '성남시 분당구' },
        { code: '41117', name: '수원시 영통구' },
      ],
    },
    { code: '26', name: '부산', children: [{ code: '26350', name: '해운대구' }] },
    { code: '30', name: '대전', children: [{ code: '30200', name: '유성구' }] },
  ],
  careerTypes: ['NEW', 'EXPERIENCED', 'ANY'],
  techStacks: [
    'Java', 'Spring Boot', 'Kotlin', 'Python', 'Node.js', 'TypeScript', 'React',
    'Vue.js', 'Swift', 'PostgreSQL', 'MySQL', 'AWS', 'Docker', 'Kubernetes',
  ],
}

const regionByCode = new Map(
  mockFilters.regions.flatMap((parent) =>
    (parent.children ?? []).map(
      (child) => [child.code, { code: child.code, name: `${parent.name} ${child.name}` }] as const,
    ),
  ),
)

type Seed = [
  title: string,
  company: string,
  category: keyof typeof category,
  regionCode: string,
  career: CareerType,
  minYears: number | null,
  maxYears: number | null,
  techStacks: string[],
]

const seeds: Seed[] = [
  ['백엔드 개발자 (Java/Spring)', '(가상) 예시회사 01', 'backend', '11680', 'EXPERIENCED', 3, 7, ['Java', 'Spring Boot', 'MySQL', 'AWS']],
  ['프론트엔드 개발자', '(가상) 예시회사 02', 'frontend', '11440', 'ANY', null, null, ['TypeScript', 'React']],
  ['신입 서버 개발자', '(가상) 예시회사 03', 'backend', '41135', 'NEW', null, null, ['Java', 'Spring Boot', 'PostgreSQL']],
  ['데이터 엔지니어', '(가상) 예시회사 04', 'data', '11560', 'EXPERIENCED', 5, null, ['Python', 'AWS', 'PostgreSQL']],
  ['iOS 앱 개발자', '(가상) 예시회사 05', 'mobile', '11680', 'EXPERIENCED', 2, 5, ['Swift']],
  ['DevOps 엔지니어', '(가상) 예시회사 06', 'devops', '41135', 'EXPERIENCED', 4, 10, ['AWS', 'Docker', 'Kubernetes']],
  ['Kotlin 백엔드 개발자', '(가상) 예시회사 07', 'backend', '11560', 'EXPERIENCED', 3, null, ['Kotlin', 'Spring Boot', 'MySQL', 'Kubernetes']],
  ['웹 프론트엔드 신입 채용', '(가상) 예시회사 08', 'frontend', '26350', 'NEW', null, null, ['TypeScript', 'Vue.js']],
  ['Node.js 서버 개발자', '(가상) 예시회사 09', 'backend', '11440', 'ANY', null, null, ['Node.js', 'TypeScript', 'PostgreSQL', 'Docker']],
  ['머신러닝 데이터 분석가', '(가상) 예시회사 10', 'data', '30200', 'ANY', null, null, ['Python']],
  ['React 프론트엔드 리드', '(가상) 예시회사 01', 'frontend', '11680', 'EXPERIENCED', 7, null, ['TypeScript', 'React', 'AWS']],
  ['인프라 운영 담당자', '(가상) 예시회사 11', 'devops', '41117', 'NEW', null, null, ['Docker']],
  ['풀스택 개발자', '(가상) 예시회사 12', 'frontend', '26350', 'EXPERIENCED', 2, 6, ['React', 'Node.js', 'MySQL']],
  ['공공 SI 자바 개발자', '(가상) 예시회사 13', 'backend', '30200', 'EXPERIENCED', 1, 3, ['Java']],
]

const sources: KnownSource[] = ['WORK24', 'SARAMIN', 'ALIO']
const sourceHomes: Record<KnownSource, string> = {
  WORK24: 'https://www.work24.go.kr/',
  SARAMIN: 'https://www.saramin.co.kr/',
  ALIO: 'https://job.alio.go.kr/',
}

const DAY = 24 * 60 * 60 * 1000
const BASE_DATE = Date.UTC(2026, 10, 30)
const isoDateTime = (offsetDays: number) =>
  `${new Date(BASE_DATE + offsetDays * DAY).toISOString().slice(0, 10)}T00:00:00+09:00`

// 페이지네이션을 확인할 수 있도록 시드를 세 번 돌려 42건을 만든다
export const mockJobs: JobDetail[] = Array.from({ length: seeds.length * 3 }, (_, index) => {
  const [title, company, categoryKey, regionCode, careerType, min, max, techStacks] =
    seeds[index % seeds.length]
  const round = Math.floor(index / seeds.length)
  const source = sources[index % sources.length]
  const alwaysOpen = index % 7 === 3
  // 잡알리오: 직무는 IT, 지역은 시도까지, 급여·연차 없음, 원문 URL은 없을 수 있다
  const isAlio = source === 'ALIO'
  const jobCategory = isAlio ? category.it : category[categoryKey]
  const province = mockFilters.regions.find((region) => regionCode.startsWith(region.code))
  return {
    id: index + 1,
    source,
    title: round === 0 ? title : `${title} (${round + 1}차)`,
    companyName: company,
    jobCategory,
    region: isAlio
      ? province
        ? { code: province.code, name: province.name }
        : null
      : (regionByCode.get(regionCode) ?? null),
    careerType,
    careerMinYears: isAlio ? null : min,
    careerMaxYears: isAlio ? null : max,
    techStacks,
    postedAt: isoDateTime(-index),
    closesAt: alwaysOpen ? null : isoDateTime(7 + ((index * 5) % 40)),
    employmentType: index % 5 === 4 ? '계약직' : '정규직',
    education: index % 4 === 0 ? '대졸 이상' : '학력 무관',
    salaryText: isAlio ? null : index % 2 === 0 ? '회사 내규에 따름' : '연봉 4,000만원 ~ 6,000만원',
    // 사람인은 상세 본문을 주지 않는다
    description: source === 'SARAMIN' ? null : [
      '[주요 업무]',
      `- ${company} 서비스의 ${jobCategory.name} 개발 및 운영`,
      '- 코드 리뷰와 기술 문서 작성',
      '',
      '[자격 요건]',
      `- ${techStacks.join(', ')} 사용 경험`,
      '',
      '※ 화면 개발용 가짜 공고입니다.',
    ].join('\n'),
    // 가짜 공고라 개별 원문이 없어 출처 첫 화면으로 연결한다
    sourceUrl: isAlio && index % 2 === 1 ? null : sourceHomes[source],
    status: 'OPEN',
  }
})
