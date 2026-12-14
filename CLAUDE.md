# Snippet Backend (Spring Boot)

## 기술 스택
- **Spring Boot 3.5.0** / Java 21 / Gradle
- **MariaDB** + JPA/Hibernate + Flyway 마이그레이션
- **Spring Security + JWT** (jjwt 0.11.5)
- **Google Cloud Vision API** (OCR 텍스트 추출)
- JSoup (웹 크롤링), Spring dotenv, Lombok

## 패키지 구조

```
com.snippet
├── config/          # SecurityConfig, CacheConfig, FirebaseConfig
├── controller/      # REST API 컨트롤러 (8개)
├── service/         # 비즈니스 로직 (10개)
├── repository/      # JPA Repository
├── entity/          # 도메인 엔티티 (4개)
├── dto/             # 요청/응답 DTO
├── security/        # JWT 인증 (Filter, Provider, UserDetails)
├── exception/       # GlobalExceptionHandler
└── util/            # AffiliateLinkGenerator
```

## 엔티티

| 엔티티 | 테이블 | 주요 필드 |
|--------|--------|-----------|
| Book | `book_tb` | isbn, title, author, coverUrl, affiliateUrl, publisher, totalPage, category |
| Snippet | `record_tb` | book(FK), user(FK), type(snippet/diary/review), text, tag, relatedPage |
| User | `user_tb` | email(unique), password, name |
| UserBook | `userbook_tb` | user(FK), book(FK), type(wish/have/borrow/return), status(none/waiting/reading/completed/dropped), readPage, startDate, endDate |
| ReadingLog | `readinglog_tb` | user(FK, CASCADE), userBook/book(FK, **SET NULL** — 서재 삭제 후에도 일별 기록 유지), fromPage, toPage, delta, source(manual/session/complete), logDate |
| RefreshToken | `refreshtoken_tb` | user(FK), token(unique, 불투명 랜덤 문자열), expireDate — 기기별 1행, refresh 시 회전 없이 만료만 연장(sliding) |

## API 엔드포인트

### SnippetController (`/api/snippets`)
- `GET /cards` - 스와이프용 카드 조회 (count, excludeIds). **공개(r_public)된 밑줄만** — 기록 작성·수정 시 `isPublic`으로 고름(기본 비공개, snippet 유형만)
- `GET /archive` - 아카이브 스니펫 조회 (ids)

### AuthController (`/api/auth`)
- `POST /register` - 회원가입
- `POST /login` - 로그인 (JWT 발급)

### BookController (`/api/books`)
- `GET /search` - 도서 검색 (query, page) — **YES24 Open API 우선**(`Yes24BookClient`, 인기도순·표지 XL·쪽수 포함),
  YES24 키 미설정·장애·한도 초과(429)·첫 페이지 결과 없음이면 국립중앙도서관 소장자료 검색으로 대체 (`BookSearchService`).
  국내 도서(ISBN 978-89·979-11)만, 전자책·세트·성인 도서·ISBN 없는 자료는 빼고 같은 ISBN은 합친다.
  책 추가 시 쪽수·출판일이 비면 YES24 상세 → 국립중앙도서관 ISBN 서지정보 순으로 채운다.
  웹·iOS·Android 모두 **10개 미만이면 마지막 페이지**로 판단하므로 걸러낸 뒤에도 페이지당 10개를 채운다.
  외부 API 장애·키 미설정은 빈 목록이 아니라 **502** (빈 목록으로 숨기면 "검색 결과 없음"과 구분이 안 됨)
- `GET /popular` - 인기 도서 (인증 불필요, 6시간 캐시) — **YES24 베스트셀러 우선**(종합, 기간 2주 초과면 월별),
  YES24 실패·키 미설정이면 도서관정보나루 인기 대출(필터를 걸면 30초 넘게 걸리기도 해서 바꿈 — 2026-11-09).
  앱은 도서관정보나루 형식(kdc·age·gender·startDt/endDt)을 그대로 보내고 서버가 바꾼다(`PopularBookService`):
  KDC 대분류 → YES24 분야, 영유아·초등 연령 → 유아·어린이 분야, 청소년 → 10대, 성별은 클라이언트별 코드(male/M/1, female/F/2) 모두 받음.
  YES24 결과는 `loanCount` 0·`kdc` 빈 값, `kdcName`은 YES24 분야 이름
- `GET /` / `GET /{id}` / `POST /` / `PUT /{id}` / `PATCH /{id}` / `DELETE /{id}`

### UserBookController (`/api/userbooks`)
- CRUD: `GET /` / `GET /{id}` / `POST /` / `PUT /{id}` / `PATCH /{id}` / `DELETE /{id}`
- `GET /monthly` - 월별 도서 조회 (year, month)
- `GET /stats/monthly` - 월별 통계
- `GET /stats/yearly` - 연간 통계
- `GET /stats/category` - 카테고리별 통계
- `GET /stats/insights` - 독서 인사이트

### RecordController (`/api/records`)
- CRUD: `GET /` / `GET /{id}` / `POST /` / `PUT /{id}` / `PATCH /{id}` / `DELETE /{id}`
- `GET /bybook` - 도서별 기록 (bookId, type)
- `GET /monthly` - 월별 기록 (type, year, month)

### UserController (`/api/users`)
- CRUD: `GET /` / `GET /{id}` / `POST /` / `PUT /{id}` / `PATCH /{id}` / `DELETE /{id}`

### ReadingLogController (`/api/readinglogs`)
- `GET /daily` - 일별 읽은 페이지 (year, month). (책, 날짜)별 delta 순합산 후 음수는 0으로 잘라 합산
- readPage가 바뀌는 모든 경로(직접 수정·타이머 세션·완독 전환)에서 로그가 쌓이며,
  `/api/readingsessions/streak`도 세션 날짜 + 로그 날짜를 합쳐 계산한다

### AdminCrawlerController (`/api/admin/crawl`)
- `POST /aladin` - 알라딘 웹 '한 문장' 페이지 크롤링. 책 정보(실제 ISBN·표지·쪽수·분류·상품 링크)는 YES24 제목 검색으로 보강
  (제목이 같고 저자가 겹치는 책 우선, 못 찾으면 페이지의 제목·저자·표지와 임시 ISBN `AL_{상품ID}`)
- `POST /yes24refresh?dryRun=true` - 기존 book_tb를 YES24 ISBN 상세로 갱신: 알라딘·국립중앙도서관·빈 표지 → YES24 XL 표지,
  빈 분류·쪽수·상품 링크만 채움(사용자가 고친 값은 유지). 기본 dryRun — 건수·예시만 반환

### OcrController (`/api/ocr`)
- `POST /` - Google Cloud Vision API를 통한 OCR 텍스트 추출

### AppVersionController (`/api/appversion`)
- `GET /?platform=ios|android&version=1.0.28` - 앱 버전 정책 조회 (인증 불필요)
- 버전 비교는 서버가 전담하고 클라이언트는 `updateRequired`/`updateAvailable`만 사용
- **fail-open**: platform/version 미전달·형식 오류, min 미설정·형식 오류, storeUrl 미설정이면
  전부 "차단 안 함"으로 응답 (설정 실수로 전 사용자가 잠기는 사고 방지)

## 보안 설정
- 공개 엔드포인트: `/api/auth/**`, `/api/snippets/**`, `/api/appversion`
- 나머지 인증 필요 (Bearer JWT)
- BCrypt 비밀번호 인코딩
- 로그인 시도 제한: 이메일+IP 기준 15분 내 5회 실패 시 15분 잠금(429). 이메일 인증코드는 5회 오답 시 폐기.
- 인증코드 발송 제한(`EmailCodeSendLimiter`): 같은 이메일 60초 쿨다운·시간당 5회, 같은 IP 시간당 10회 초과 시 429(+Retry-After).
- 가입 여부 비노출: 로그인 실패는 이메일 없음/비번 불일치 모두 400 "이메일 또는 비밀번호가 올바르지 않습니다."(없는 이메일도 BCrypt 비교로 시간 맞춤).
  `/emailcode`는 가입된 이메일이어도 200을 주고 코드 대신 "이미 가입된 계정" 안내 메일을 보낸다. `/register`는 코드 검증을 먼저 한다.
  위 제한들은 전부 **인메모리**(단일 인스턴스 전제) — 스케일아웃 시 Redis 등으로 이전 필요
- CORS: `CORS_ALLOWED_ORIGINS` 환경변수

## Flyway 마이그레이션
V1~V36까지 적용. `src/main/resources/db/migration/` 참조.
V36은 사용자 FK 컬럼 이름 정리(`rt_user_id`→`rt_user`, `rg_userid`→`rg_user`) — 적용 뒤에는 이전 버전 서버가
기동하지 못하므로, 이전 이미지로 되돌릴 땐 V36 파일 주석의 되돌리기 SQL을 먼저 실행한다.

⚠️ `user_tb`를 참조하는 FK를 새로 추가할 때는 반드시 `ON DELETE CASCADE`(또는 의도적으로
`SET NULL`)를 명시할 것. 기본값 RESTRICT로 두면 회원 탈퇴가 전부 실패한다 (V30에서 수정).

## 환경변수
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` - DB 접속
- `JWT_SECRET` - JWT 서명 시크릿 (Base64, 필수 — 미설정 시 기동 실패. 로컬 기본값은 `application-local.yml`에만 있음)
- `ADMIN_EMAILS` - 관리자 이메일(콤마 구분). 사용자/도서 CRUD는 관리자 전용, 미설정 시 전부 거부
- `CRAWLER_USER_EMAIL` - 크롤링 문장 작성자 시스템 계정 (기본 crawler@gowoobro.com, V34가 생성·로그인 불가)
- `NATIONAL_LIBRARY_KEY` - 국립중앙도서관 OpenAPI 인증키 (도서 검색 + 책 추가 시 ISBN 서지정보로 쪽수·출판일 보완).
  알라딘 OpenAPI는 2026-10-30 서비스 종료(신규 키 발급도 9/4 종료)되어 `ALADIN_API_KEY`·`ALADIN_TTB_KEY`는 더 이상 쓰지 않는다
- `YES24_API_KEY` - YES24 Open API 키 (도서 검색 1순위, developers.yes24.com 발급 — 키당 초당 10회·일 20,000회). 비우면 국립중앙도서관만 사용
- `KYOBO_PARTNER_ID`, `YES24_PARTNER_ID` - 제휴 마케팅
- `CORS_ALLOWED_ORIGINS` - CORS 허용 origin
- `GOOGLE_CLOUD_PROJECT_ID` - Google Cloud 프로젝트 ID (OCR)
- `GOOGLE_APPLICATION_CREDENTIALS` - Google Cloud 인증 JSON 파일 경로 (OCR)
- `APP_MIN_VERSION_IOS`, `APP_MIN_VERSION_ANDROID` - 이 버전 미만이면 앱 사용 차단 (강제 업데이트).
  **비워두면 강제 업데이트 비활성** — 올리는 순간 그보다 낮은 버전 사용자는 전부 앱에서 잠기므로 주의
- `APP_LATEST_VERSION_IOS`, `APP_LATEST_VERSION_ANDROID` - 최신 버전 (권장 업데이트 안내용, 스킵 가능)
- `APP_STORE_URL_IOS`, `APP_STORE_URL_ANDROID` - 스토어 이동 URL (기본값 있음)
- `APP_UPDATE_MESSAGE` - 업데이트 안내 문구 (미설정 시 클라이언트 기본 문구)

## 컨벤션
- API URL에 하이픈(-) 사용 금지 (camelCase 또는 소문자 연결)
- 테이블명: `*_tb` 접미사
- 컬럼명: `{테이블약어}_{이름}` (접두사 뒤 밑줄 없음). 사용자 FK는 `{테이블약어}_user`
- JPA ddl-auto: `validate` (스키마 변경은 Flyway로만)
- 서버 포트: 8008
