# 고용24(워크넷) 채용정보 Open API

조사일 2026-12-01. 공식 명세 기준이며 **정상 응답은 받아 본 적이 없다**(아래 실측 참고). 구현: `source/work24/Work24Client`.

## 결론
- **2026-12-01 실측: 개인회원 키로는 목록 API 를 쓸 수 없다.** 발급받은 키로 호출하면 HTTP 200 +
  `<GO24><error>개인회원은 사용할 수 없는 OPEN-API입니다.</error></GO24>`. 기업회원 키가 없으면 이 소스는 비워 둔다
  (`WORK24_API_KEY=`).
- 안내 페이지에도 "OPEN-API는 고용24 기업회원 전용 서비스입니다."라고 되어 있다.
- 키가 없거나 막혀도 다른 소스 수집에는 영향이 없다 (sync_run 에 FAILED 기록).
- 상세 API 에 **본문(`jobCont`)과 키워드(`srchKeywordNm`)** 가 있다. 기술 스택 전용 필드는 없다.

## 호출
- 목록 `GET https://www.work24.go.kr/cm/openApi/call/wk/callOpenApiSvcInfo210L01.do`
  `authKey`, `callTp=L`, `returnType=XML`, `startPage`(1~1000), `display`(최대 100), 선택: `occupation`·`region`(`|` 구분), `career`, `keyword`, `sortOrderBy` 등
- 상세 `GET .../callOpenApiSvcInfo210D01.do` `authKey`, `callTp=D`, `returnType=XML`, `wantedAuthNo`, `infoSvc=VALIDATION`
- 응답은 XML 만. 오류는 HTTP 200 + `<GO24><error>…</error></GO24>`.
- 호출 한도: 명세에서 확인 못 함. 목록 10쪽, 상세 200건/회로 제한해 두었다.
- 명세: https://www.work24.go.kr/cm/e/a/0110/selectOpenApiSvcInfo.do?fullApiSvcId=000000000000000000000000000000

## 응답 필드
- 목록 `wantedRoot/wanted`: `wantedAuthNo, company, busino, indTpNm, title, salTpNm, sal, minSal, maxSal, region, holidayTpNm,
  minEdubg, maxEdubg, career, regDt, closeDt, infoSvc, wantedInfoUrl, wantedMobileInfoUrl, zipCd, strtnmCd, basicAddr, detailAddr, empTpCd, jobsCd, smodifyDtm`
- 상세 `wantedDtl`: `corpInfo/*`, `wantedInfo/{jobsNm, wantedTitle, jobCont, receiptCloseDt, empTpNm, salTpNm, enterTpNm, eduNm, pfCond,
  keywordList/srchKeywordNm, dtlRecrContUrl, jobsCd, regionCd, empTpCd, enterTpCd(N/E/Z), …}`, `empchargeInfo/*`(담당자 연락처 — 저장하지 않는다)

## 코드 체계
- 직종: https://openapi.work.go.kr/opi/opi/common/useApi/apiCdList.do?cdGbn=jobs (xls). 수집 대상은 `application.yml` 의 133xxx(웹 기획자 133302 제외)·134xxx·135xxx
- 지역: 같은 주소 `cdGbn=region` (xls). 5자리 코드. **우리 `region` 테이블의 코드 체계로 채택** (광주·전남은 `전남광주` 12000)
- 경력: N 신입, E 경력, Z 관계없음 / 고용형태: 10, 11, 20, 21, 4

## 미검증 (실제 키 필요)
`regDt`·`closeDt`·`career` 문자열 형식은 명세에 없다. 날짜 패턴을 찾아 해석하며, `regDt` 해석에 실패하면 그 공고는 건너뛴다.
`smodifyDtm` 기반의 상세 재수집은 하지 않는다(본문은 최초 1회).

## 이용 조건
공공데이터포털(데이터 번호 3038225)의 이용허락범위: **공공누리 제4유형 (출처표시, 상업적 이용 금지, 변경 금지)**.
https://www.data.go.kr/data/3038225/openapi.do . 화면에 출처 표기, 본문은 원문 그대로 표시, 비영리 운영.

## 대안 (채택: [alio.md](alio.md))
재정경제부 **공공기관 채용정보 조회서비스** https://www.data.go.kr/data/15125273/openapi.do
- 이용허락범위 제한 없음, 개발계정 자동승인·일 1,000회 (운영계정은 심의), REST JSON, `https://apis.data.go.kr/1051000/recruitment/{list,detail}`
- 필드: 제목, 기관명, NCS 분류, 근무지역, 고용유형, 학력, 접수기간, 지원자격·우대 내용, 원문 URL
- 한계: 공공기관 공고만 있어 개발 직무 물량이 적을 수 있고, 직무 본문은 첨부파일 위주일 수 있다(미확인).
