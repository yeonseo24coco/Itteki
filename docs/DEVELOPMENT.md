# Itteki 개발 노트

> 이 문서는 개발하며 쌓은 상세 규칙·API·설계 메모입니다. 프로젝트 소개와 실행 방법은 [README](../README.md)를 보세요.

한국인의 일본 비자(워킹홀리데이·유학·취업 등)를 신청부터 귀국까지 서류·할 일·일본어 표현·커뮤니티로 지원하는 서비스.

- 비자 종류는 데이터(`VisaType` + 템플릿)로 추가한다. 코드에 특정 비자 전용 로직을 두지 않는다.
- MVP 데이터: 워킹홀리데이부터 (로컬에는 워킹홀리데이·유학·취업 규칙 데이터가 `SampleDataLoader`로 들어간다 — `docs/research/`의 공식 출처 조사값 + 권장 일정)
- 구조: Spring Boot 모놀리식 + 도메인별 패키지
- 엔티티·연관관계: [docs/ERD.md](ERD.md)

## 기술 스택

| 구분 | 선택 |
|---|---|
| 언어 | Java 17 |
| 프레임워크 | Spring Boot 3.x, Spring Data JPA, Spring Security |
| 화면 | React + TypeScript (Vite, React Router), `frontend/` |
| DB | MariaDB, H2 (기본 로컬·테스트) |
| AI | Claude Haiku 5.5 (`claude-haiku-5-5`), 공식 Java SDK `com.anthropic:anthropic-java` — `ai` 패키지 안에서만 호출 |
| 빌드 | Gradle |

## 실행

필요: JDK 17+, Node.js (Gradle은 저장소의 `gradlew` Wrapper 8.14.3을 쓴다)

**개발** — 서버 두 개를 띄운다. Vite가 `/api` 요청을 8080으로 프록시하므로 CORS 설정이 필요 없다.

```bash
./gradlew bootRun       # 백엔드 :8080, local 프로필, DB_URL 없으면 H2 인메모리
cd frontend && npm install && npm run dev   # 프론트 :5173 ← 브라우저는 여기로 접속
```

**배포 빌드** — React 빌드 결과를 `src/main/resources/static`으로 내보내 jar 하나로 배포한다.

```bash
cd frontend && npm run build
./gradlew bootJar
```

환경변수는 `.env.example` 참고. API 키·비밀번호는 저장소에 올리지 않는다.

## 인증 방식

JWT(무상태) — Spring Security OAuth2 Resource Server(Nimbus, HS256). 세션·formLogin·CSRF 토큰은 쓰지 않는다.

- **Access token**: 15분, `Authorization: Bearer` 헤더. 응답 바디로만 받고 프런트는 **메모리에만** 보관한다(localStorage·쿠키 저장 금지).
  claims = `iss`, `sub`(userId), `email`, `nickname`, `role`, `iat`, `exp`, `jti`. 서버는 클레임으로 `LoginUser`를 만들어
  컨트롤러에서 그대로 `@AuthenticationPrincipal LoginUser`로 받는다(DB 조회 없음).
- **Refresh token**: 14일, 불투명 랜덤값(32바이트). 쿠키 `refresh_token`(HttpOnly, SameSite=Strict, Path=`/api/auth`, Secure=운영 true).
  DB(`refresh_token`)에는 SHA-256 해시만 저장. 사용할 때마다 회전하고, 이미 회전된 토큰이 다시 오면 탈취로 보고 그 로그인(family) 전체를 무효화한다.
- 서명 키: 환경변수 `JWT_SECRET`(Base64, 32바이트 이상). 키 실값은 저장소에 없다. **local 프로필은 `JWT_SECRET`이 비어 있으면 기동 시 임시 키(48바이트, SecureRandom)를 만들고 WARN을 남긴다 — 재시작하면 모든 로그인이 풀린다**(고정하려면 설정). local 이외 프로필은 키가 없거나 짧으면 기동 실패.

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/auth/signup` | JSON `email`, `password`, `nickname` → 201 / 400 / 409 |
| POST | `/api/auth/login` | JSON `email`, `password` → 200 `{ accessToken, expiresIn, user }` + refresh 쿠키 / 401 `LOGIN_FAILED` |
| POST | `/api/auth/refresh` | refresh 쿠키 → 200 `{ accessToken, expiresIn, user }` + 새 쿠키 / 401(쿠키 삭제) |
| POST | `/api/auth/logout` | 이 기기의 refresh 무효화 + 쿠키 삭제 → 200 |
| GET | `/api/users/me` | 내 정보 / 401 |
| PUT | `/api/users/me/password` | `{ currentPassword, newPassword }` → 200 새 토큰 + 쿠키. 다른 기기 로그아웃. 틀린 현재 비밀번호 400 `INVALID_PASSWORD` |
| DELETE | `/api/users/me` | `{ password }` → 200, 탈퇴(개인정보 익명화 소프트 삭제 + 모든 refresh 무효화 + 쿠키 삭제) |

- 401 응답: 만료된 access는 `error.code = "TOKEN_EXPIRED"`(프런트가 refresh 후 1회 재시도), 그 외 `UNAUTHORIZED`. 리다이렉트하지 않는다.
- 로그아웃·비밀번호 변경은 refresh token만 무효화한다. **이미 발급된 access token은 만료(최대 15분)까지 유효**하다(무상태 JWT의 한계로 허용).
- CSRF: API는 쿠키로 인증하지 않으므로 CSRF 대상이 아니다. 쿠키를 쓰는 login·refresh·logout은 SameSite=Strict + `Origin` 헤더 검사(같은 출처 또는 `ALLOWED_ORIGINS`만, 불일치 403).
- CORS: 기본 비활성(개발은 Vite 프록시로 같은 출처). 프런트를 다른 출처에서 띄울 때만 `ALLOWED_ORIGINS`에 명시(와일드카드 금지).
- 보안 헤더: CSP(`default-src 'self'`, 스크립트 자기 출처만, 폰트·스타일 `cdn.jsdelivr.net` 허용, `frame-ancestors 'none'`), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy`(카메라·마이크·위치 등 차단), HSTS는 prod만. local의 `/h2-console`은 별도 체인(같은 출처 프레임 허용).
- 운영 DB(`ddl-auto: validate`)에는 `refresh_token` 테이블과 `users.withdrawn_at` 컬럼을 먼저 추가해야 한다.

**운영 관리자 만들기** (비밀번호는 저장소·환경변수에 두지 않는다 — `AdminBootstrap`)

1. 환경변수 `ADMIN_EMAIL`에 관리자로 쓸 이메일을 설정한다.
2. 서비스에서 그 이메일로 일반 회원가입을 한다 (비밀번호는 본인이 정한다).
3. 서버를 재시작한다 → 시작 시 ADMIN이 한 명도 없으면 그 계정을 ADMIN으로 승격하고 기존 로그인을 끊는다(다시 로그인하면 반영).
   - 가입 전에 재시작하면 경고 로그만 남기고 다음 시작 때 다시 시도한다. 탈퇴한 계정은 승격하지 않는다.
   - ADMIN이 이미 있으면 `ADMIN_EMAIL`이 남아 있어도 아무것도 하지 않는다(재승격·권한 변경 없음). 승격 뒤에는 지워도 된다.
   - 로컬은 데모 관리자(`DemoAccountLoader`)가 있으므로 이 기능이 동작하지 않는다.
- 배포 빌드에서 화면 경로(`/timeline` 등)는 `SpaWebConfig`가 `index.html`로 돌려준다 (실제 정적 파일은 그대로 제공)

## 주요 API

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/visa-types` | 등록 가능한 비자 종류 (`baseDateTypes`: 그 비자의 활성 할 일이 쓰는 기준일 종류, 고정 순서) |
| POST | `/api/user-visas` | 내 비자 등록 + 할 일·서류 자동 생성 |
| GET | `/api/user-visas`, `/api/user-visas/{id}` | 내 비자 목록·상세 |
| PUT | `/api/user-visas/{id}/base-dates` | 기준일 변경 → 미완료 할 일 마감일 재계산 |
| GET | `/api/tasks?userVisaId=` | 타임라인 (단계별 할 일 + 서류 + D-day). 각 task에 `dueRuleOfficial`(공식 기한이면 true, 권장 일정이면 false)·`sourceUrl`(공식 페이지, 없으면 null) |
| PATCH | `/api/tasks/{id}/status` | 할 일 상태 변경 (TODO / IN_PROGRESS / DONE / SKIPPED) |

## AI 기능 (M6)

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/ai/usage` | `{ used, limit, remaining }` 오늘(Asia/Seoul) 사용량 |
| POST | `/api/ai/qna` | `{ question(≤500), userVisaId? }` → `{ historyId, answer, answerable, sources[{id,title,url}], remaining }` |
| GET | `/api/ai/qna/history?page=0&size=20` | `{ items[{id, question, answer, answerable, sources, createdAt}], hasNext }` 최신순 |
| GET | `/api/ai/writings` | 내 초안 목록 `[{ id, writingType, writingTypeLabel, title(앞 30자), revision, reviewed, updatedAt }]` |
| POST | `/api/ai/writings` | `{ writingType: REASON_LETTER\|ACTIVITY_PLAN, content(≤5000), userVisaId? }` → `WritingDraftResponse` |
| GET / PUT | `/api/ai/writings/{id}` | 조회 / `{ content }` 수정(revision+1, 피드백 비움). 남의 초안 404 `WRITING_NOT_FOUND` |
| POST | `/api/ai/writings/{id}/review` | 첨삭 → `feedback { summary, strengths[], improvements[{point, suggestion}] }` |
| POST | `/api/ai/phrases` | `{ situation(≤200) }` → `{ japanese, reading(히라가나), korean, note, cached, remaining }` |

에러: 429 `AI_DAILY_LIMIT_EXCEEDED`, 502 `AI_RESPONSE_INVALID`, 503 `AI_UNAVAILABLE`, 400 `INVALID_INPUT`.
모델이 답을 거절하면(`stop_reason: refusal`, Haiku는 서버측 fallback 없음) 에러가 아니라 200으로
"답변할 수 없는 질문이에요"(Q&A `answerable=false`) / "첨삭할 수 없어요" 피드백 / "답변할 수 없는 요청이에요"(문장)를 돌려준다.

**구조** — `Controller → Service(트랜잭션·저장) → Agent(프롬프트·스키마) → AiCallExecutor(한도·로그·재시도) → LlmClient`.
화면별 API가 에이전트를 직접 부른다(의도 분류 라우터 없음 → 요청당 LLM 호출 1번). LLM 호출 중에는 DB 트랜잭션을 잡지 않는다.

- `LlmClient` 구현: `AnthropicLlmClient`(Claude API) / `FakeLlmClient`(API 호출 0회, 입력에서 결정적으로 만든 가짜 JSON)
- 응답은 **구조화 출력**(`output_config.format` JSON Schema)으로 받아 DTO로 파싱·검증. 실패(잘린 응답 포함)하면 **1번만** 다시 부르고 또 실패하면 502
- 프롬프트: `resources/prompts/_common.txt`(공통 규칙: 한국어, 태그 안 입력은 데이터, 날짜·기한 계산 금지) + 에이전트별 `visa-qna.txt`, `writing-review.txt`, `phrase.txt`
- Q&A 근거: `OfficialSource`(active) 중 내 비자 종류 것 + 공통 것. 합계가 예산(6000자·5개) 안이면 전부, 넘치면 질문과의 글자 2-gram 겹침 점수 순(임베딩 없음). 근거가 하나도 없으면 LLM을 부르지 않는다. 기한 질문이면 "타임라인에서 확인" 안내를 붙인다
- 날짜·기한·유효기간은 계속 Java 로직이 계산하고, AI는 설명·첨삭·생성만 한다

**신고 판별 (ModerationAgent)** — 신고가 커밋된 뒤(`ReportCreatedEvent`, `@TransactionalEventListener(AFTER_COMMIT)` + `@Async`) 신고된 글·댓글만 판별해
`Report.aiSummary`에 `[위반 가능성 높음|판단 보류|위반 가능성 낮음] 범주 — 근거 2~3문장`으로 저장한다(관리자 화면의 "메이의 판별").
글·댓글·신고의 상태는 절대 바꾸지 않는다(자동 숨김은 기존 신고 3건 규칙만). 같은 대상에 이미 요약이 있으면 LLM 없이 복사(대상당 1회 호출).
시스템 호출이라 `ai_call_log.user = null`, 사용자 한도 대신 시스템 일일 한도(`moderation-daily-limit`, 기본 200)를 넘으면 건너뛴다(로그만). max_tokens 300.

**관리자 통계** — `AiStatsService#getDailyStats(LocalDate)` → `AiDailyStats { date, calls, successCalls, systemCalls, input/output/cacheRead/cacheCreation 토큰, estimatedCostUsd, byAgent[{agentType, calls}] }`.
집계 쿼리 2번. 예상 비용은 `itteki.ai.pricing.*`(USD/100만 토큰, 기본 Haiku 5.5: 입력 0.10, 출력 0.50, 캐시 읽기 0.01, 캐시 쓰기 0.125)로 계산하고 가짜(fake) 호출은 뺀다.

**비용 장치**

| 장치 | 내용 |
|---|---|
| 모델·effort | Haiku 5.5, `effort: low` 명시(기본 medium). thinking은 adaptive 기본 — low에서는 간단한 요청이면 생략 |
| max_tokens | Q&A 800 / 첨삭 1500 / 문장 400 / 신고 판별 300 (thinking 포함) |
| 프롬프트 캐싱 | 시스템 프롬프트(+ Q&A 근거 묶음, id 순 정렬)를 앞에 고정하고 `cache_control`. 사용자 입력은 user 메시지에만. Haiku 5.5 최소 캐시 길이(512토큰)보다 짧은 접두부는 캐시되지 않는다 |
| 일일 한도 | 사용자별 하루 20회(`daily-limit-per-user`). 성공·실패 모두 셈, 파싱 재시도는 같은 요청이라 1회 |
| 동시 요청 | `users` 행에 `SELECT … FOR UPDATE` 후 "오늘 건수 세기 → 예약 로그 insert"를 한 트랜잭션에서 → 같은 사용자의 동시 요청이 한도를 넘지 못함(DB 락이라 서버 여러 대도 유효) |
| 문장 DB 캐시 | 상황 텍스트 정규화(공백·대소문자) SHA-256 키(`ai_phrase_cache`). 적중하면 LLM·한도·로그 없음. 거절 응답은 캐시 안 함 |
| 입력 제한 | 질문 500자, 상황 200자, 글 5000자 |
| 로그 | `ai_call_log`: 에이전트, 모델(fake면 `fake`), input/output/cache read/cache write 토큰, 시도 횟수, 지연 시간, 성공 여부, 오류 코드. 사용자 입력·키는 남기지 않는다 |

**키 설정**

- `itteki.ai.mode`(`ITTEKI_AI_MODE`): local·test 기본 `fake`, prod 기본 `anthropic`
- 키는 저장소·yml에 두지 않는다. `ANTHROPIC_API_KEY` 환경변수(없으면 SDK 기본 자격 증명 체인: `ant auth login` 프로필 등)
- anthropic 모드인데 자격 증명이 없으면 기동 시 경고 로그, 요청은 503 `AI_UNAVAILABLE`
- 로컬에서 실제 API로 확인하려면: `$env:ITTEKI_AI_MODE="anthropic"; $env:ANTHROPIC_API_KEY="..."` 후 `bootRun` (호출마다 과금)
- 운영 DB(`ddl-auto: validate`)에는 `ai_phrase_cache` 테이블, `ai_call_log`의 `usage_date`·`cache_read_tokens`·`cache_creation_tokens`·`attempts` 컬럼(+ 인덱스 `(user_id, usage_date)`), `chat_history.answerable` 컬럼을 먼저 추가해야 한다

## 커뮤니티 (M7)

모든 경로 로그인 필요. 작성자 id는 내보내지 않고 `mine: boolean`으로 알려준다. 목록은 Slice(`{ items, hasNext }`, size 최대 50).

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/posts?category=&q=&page=0&size=20` | ACTIVE 글 최신순. `q`는 제목·본문 부분 일치(대소문자 무시). `PostSummary { id, category, categoryLabel, title, excerpt(100자), authorNickname, likeCount, commentCount, viewCount, createdAt, mine }` |
| GET | `/api/posts/categories` | `[{ code, label }]` |
| GET | `/api/posts/{id}` | `PostDetail { …, content, status, liked, updatedAt, edited }`, 조회수 +1. HIDDEN은 작성자·관리자만(그 외 404 `POST_NOT_FOUND`), DELETED는 모두 404 |
| POST | `/api/posts` | `{ category, title(≤200), content(≤10000) }` → 201 `PostDetail` |
| PUT / DELETE | `/api/posts/{id}` | 수정은 작성자만(403 `FORBIDDEN`), 삭제는 작성자·관리자(소프트 삭제) |
| PUT / DELETE | `/api/posts/{id}/like` | `{ liked, likeCount }` 멱등 |
| GET | `/api/posts/{id}/comments` | 최상위 댓글 오래된 순 + `replies`(1단계). `{ id, content(삭제·숨김이면 null), deleted, hidden, authorNickname, mine, createdAt, replies }`. 답글이 없는 삭제 댓글·삭제된 답글은 목록에서 빠진다 |
| POST | `/api/posts/{id}/comments` | `{ content(≤1000), parentId? }` → 201. 답글의 답글은 원 댓글에 붙는다 |
| PUT / DELETE | `/api/comments/{id}` | 수정은 작성자, 삭제는 작성자·관리자(소프트 삭제) |
| POST | `/api/reports` | `{ targetType: POST\|COMMENT, targetId, reason, detail?(≤500) }` → 201 `{ id }`. 중복 409 `ALREADY_REPORTED`, 자기 글 400, 없는·안 보이는 대상 404 |
| GET | `/api/reports/reasons` | `[{ code, label }]` |
| GET | `/api/admin/reports?status=PENDING&page=0&size=20` | 관리자. 대상별로 묶은 신고(최근 신고 순): `{ targetType, targetId, postId, title, content, authorNickname, reportCount, reasons{사유: 건수}, details[], latestReportedAt, targetStatus, aiSummary }` |
| POST | `/api/admin/reports/resolve` | 관리자. `{ targetType, targetId, action: HIDE\|RESTORE }` → HIDE: 숨김 + 대기 신고 ACCEPTED / RESTORE: 복구 + REJECTED |
| GET | `/api/admin/dashboard` | 관리자. `{ users{total(탈퇴 제외), todaySignups, withdrawn}, visas{total, byType[{name,count}] 많은 순}, reports{pendingTargets, autoHiddenTargets}, ai{date, calls, successCalls, systemCalls, inputTokens, outputTokens, cacheReadTokens, cacheCreationTokens, estimatedCostUsd(number), byAgent[{agentType,calls}]}, generatedAt }`. "오늘"은 Asia/Seoul. 모두 COUNT·GROUP BY 집계 |

- **대시보드 신고 집계**: `pendingTargets` = PENDING 신고가 있는 대상(글·댓글) 수, `autoHiddenTargets` = 지금 숨김 상태(글 HIDDEN, 댓글 hidden·미삭제)이면서 PENDING 신고가 남은 대상 수(= 자동 숨김되어 관리자 확인 대기 중). HIDE/RESTORE로 처리하면 둘 다에서 빠진다.
- **자동 숨김**: 서로 다른 사용자의 대기(PENDING) 신고가 3건(`CommunityPolicy.AUTO_HIDE_REPORT_THRESHOLD`)이 되면 글은 HIDDEN, 댓글은 `hidden=true`. 관리자가 RESTORE하면 그 신고들은 REJECTED라 다시 3건이 쌓여야 숨겨진다.
- 신고 저장 뒤 `ReportCreatedEvent(reportId)` 발행 (지금은 리스너 없음 → 이후 ModerationAgent가 구독해 `aiSummary`를 채운다).
- 조회수·좋아요·댓글 수는 벌크 update 쿼리로 증감(동시 요청 갱신 손실 방지). 목록·댓글은 작성자 fetch join으로 쿼리 수 일정.
- 로컬 데모: `demo@itteki.test`(일반), `admin@itteki.test`(관리자)와 `[샘플]` 글·댓글이 서버 시작 시 생성된다(local 프로필 전용). 비밀번호는 저장소에 없다 — 환경변수 `DEMO_USER_PASSWORD`/`DEMO_ADMIN_PASSWORD`로 지정하거나, 지정하지 않으면 서버를 켤 때마다 무작위로 만들어 **로컬 콘솔 로그에만** 한 번 출력한다.
- 운영 DB(`ddl-auto: validate`)에는 `post.edited_at` 컬럼과 `comments.hidden` 컬럼(boolean, not null, 기본 false)을 먼저 추가해야 한다.

## 홈 화면

모든 경로 로그인 필요. 홈 모듈은 테이블이 없고 다른 모듈 서비스를 조합한다. 날짜 계산(D-day·남은 일수)은 서버 `Clock`(Asia/Seoul).

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/home/summary` | 가장 최근 등록 비자 기준 `{ visa: null \| { id, visaTypeName, countryName, statusLabel, departureDate, daysUntilDeparture }, progress: null \| { closed, total }, documents: null \| { prepared(READY+SUBMITTED), total }, upcomingTasks[{ id, title, dueDate, daysLeft, overdue }] }`. upcomingTasks = 미완료 중 마감 지남 또는 7일 이내, 마감 빠른 순 최대 3개. 쿼리 2번(비자 + 타임라인 fetch join) |
| GET | `/api/home/phrase-of-the-day` | `PhraseResponse`(favorite 포함). 표현 id 순 목록에서 `오늘.toEpochDay() % 개수`번째 → 날짜마다 결정적. 표현이 없으면 `data` 없음 |
| GET | `/api/home/popular-posts` | `[{ id, title, categoryLabel, likeCount, commentCount }]` 최근 14일 ACTIVE 글 중 (좋아요×2 + 댓글) 상위 3개(같으면 최신순), 모자라면 최신 ACTIVE 글로 채움. 쿼리 1~2번 |
| GET | `/api/home/news` | `{ items[{ title, link, source, publishedAt }], updatedAt, sample }` 최대 6개, 최신순 |
| GET | `/api/home/exchange-rate` | `{ currency: "JPY", unit: 100, krw, baseDate, source: "한국수출입은행", sample }` |

**뉴스** — 네이버 검색 API 뉴스(`GET https://openapi.naver.com/v1/search/news.json`, 헤더 `X-Naver-Client-Id`·`X-Naver-Client-Secret`, `sort=date`, `display=10`)를
`itteki.home.news.keywords`(기본: 일본 비자 / 워킹홀리데이 일본 / 일본 입국 / 엔화 환율)마다 부른 뒤 링크 기준 중복 제거 → 최신순 6개.

- 제목의 `<b>` 등 태그 제거 + HTML 엔티티 디코드. **본문 요약(description)은 읽지도 내보내지도 않는다**(저작권 — 제목·링크·날짜만)
- 링크는 `originallink`(언론사 원문) 우선, 없거나 http/https가 아니면 `link`(네이버 뉴스). 둘 다 아니면 기사 제외. `source`는 링크 도메인(`www.` 제외)
- `publishedAt`은 `pubDate`(RFC 1123, 예 `Mon, 26 Sep 2016 07:50:00 +0900`)를 Asia/Seoul로 바꾼 값

**환율** — 한국수출입은행 현재환율 API(`GET https://oapi.koreaexim.go.kr/site/program/financial/exchangeJSON?authkey=&searchdate=yyyyMMdd&data=AP01`, 2026-04-30부터 구 도메인 www 중단)의
`cur_unit = "JPY(100)"` 행 `deal_bas_r`(매매기준율, `"1,099.44"`처럼 쉼표 포함 문자열 → 쉼표 제거). 비영업일·영업일 11시 이전엔 빈 응답이라 오늘부터 하루씩 최대 7일 전까지 거슬러 조회해 처음 값이 있는 날을 `baseDate`로 쓴다.
`result`가 1이 아니면(2 DATA 코드 오류, 3 인증키 오류·파기, 4 일일 1,000회 초과) 실패로 본다.

**캐시·실패 처리** (`RefreshingCache`, 서버 메모리, 시각은 `Clock`)

| | 뉴스 | 환율 |
|---|---|---|
| 캐시 TTL (그 안에는 외부 호출 없음) | 30분 | 6시간 |
| 외부 실패 시 | 마지막 성공 결과(`updatedAt` = 그때 시각), 없으면 `items: []` | 마지막 성공 값, 없으면 `krw: null, baseDate: null` |
| 실패 후 재시도 대기 | 5분 | 10분 |
| 타임아웃 | 연결·응답 각 4초 | 같음 |

- 500을 내지 않는다. 키워드 일부만 실패하면 성공한 키워드 결과로 갱신, 모두 실패해야 실패로 본다
- 동시에 만료되면 한 요청만 외부를 부르고, 이미 값이 있으면 다른 요청은 기다리지 않고 이전 값을 받는다
- 로그에는 실패 종류만 남긴다(요청 URL·인증키·응답 원문은 남기지 않음 — 수출입은행 키는 쿼리스트링에 들어가므로 예외 메시지도 쓰지 않는다)

**키 설정 (샘플 모드)** — 키는 저장소·yml에 두지 않고 환경변수로만 넣는다.

| 환경변수 | 용도 | 없으면 |
|---|---|---|
| `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET` | 네이버 개발자 센터 애플리케이션(사용 API: 검색). 하루 25,000회 | `[샘플]` 기사 4개(`https://example.com/...`), `sample: true` |
| `EXIM_AUTH_KEY` | 한국수출입은행 Open API 인증키. 하루 1,000회 | 100엔 = 900.00원 샘플, `sample: true` |

`itteki.home.news.enabled` / `itteki.home.exchange.enabled`를 `false`로 두면 키가 있어도 샘플 모드다(테스트는 이 방식 + `MockRestServiceServer`로 외부 호출 없이 검증).
로컬에서 실제 API 확인: `$env:NAVER_CLIENT_ID="..."; $env:NAVER_CLIENT_SECRET="..."; $env:EXIM_AUTH_KEY="..."` 후 `bootRun` → 시작 로그 "홈 뉴스: 네이버 뉴스 검색 API" 확인.

## 관리자 데이터 관리 (공식 문서·비자 규칙)

모두 `/api/admin/**` (ADMIN 전용). 삭제 대신 **비활성화**(사용자 데이터가 참조), 모든 변경·반영은 `AdminAuditLog`에 기록. 검증 실패 400, 중복 409, 없으면 404.

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/admin/sources?active=&q=` | 공식 문서 목록 `{ id, title, url, publisher, visaTypeId, visaTypeName, retrievedOn, active, sample("[샘플]" 시작), contentLength, updatedAt }` |
| GET / POST | `/api/admin/sources`, `/{id}` | 상세(+`content`) / 등록 `{ title, url(http·https만), publisher?, visaTypeId?, content(1~50000), retrievedOn }` → 201 |
| PUT / PATCH | `/api/admin/sources/{id}`, `/{id}/active` | 수정 / `{ active }`. AI Q&A는 매 요청 DB에서 읽으므로 즉시 반영 |
| GET | `/api/admin/countries` | `[{ id, code, name }]` |
| GET / POST | `/api/admin/visa-types` | `{ id, code, name, description, countryId, countryName, active, sortOrder, taskTemplateCount, userVisaCount }` / 등록 `{ countryId, code(영문 대문자·숫자·_), name, description?, sortOrder }` (코드 중복 409) |
| PUT / PATCH | `/api/admin/visa-types/{id}`, `/{id}/active` | 수정(코드·국가는 변경 불가) / 활성 토글 (비활성 비자는 신규 등록 불가) |
| GET / POST | `/api/admin/visa-types/{id}/stages` | `{ id, name, sortOrder, taskTemplateCount }` / `{ name, sortOrder }` |
| PUT / DELETE | `/api/admin/stages/{id}` | 수정 / 삭제 (할 일 템플릿이 있으면 409 `STAGE_IN_USE`) |
| GET / POST | `/api/admin/visa-types/{id}/task-templates` | 비활성 포함 목록(`stageName`, `baseDateLabel`, `dueRuleOfficial`, `sourceUrl`, `userTaskCount`, `documents[]`) / 등록 `{ stageId, title, description?, baseDateType?, offsetDays?(±3650), sortOrder, dueRuleOfficial?(기본 false), sourceUrl?(http/https만, ≤500자, 아니면 400) }` — baseDateType·offsetDays는 둘 다 있거나 둘 다 없어야 함. 수정(PUT)에서 `dueRuleOfficial`을 생략하면 false가 된다 |
| PUT / PATCH | `/api/admin/task-templates/{id}`, `/{id}/active` | 수정 / 활성 토글 |
| POST | `/api/admin/task-templates/{id}/documents` | 서류 템플릿 `{ name, description?, issuer?, validityDays?(1~3650), formVersion?, applicantCondition(ALL\|MILITARY_NOT_COMPLETED), required, sortOrder }` → 201 |
| PUT / PATCH | `/api/admin/documents/{id}`, `/{id}/active` | 수정 / 활성 토글. 비활성 서류 템플릿은 신규 생성·프로필 동기화·체크리스트에서 제외(이미 만든 사용자 서류는 그대로) |
| GET / POST | `/api/admin/visa-types/{id}/periods` | `{ id, applicationYear, roundNo, startDate, endDate, note }` / 등록 (시작 ≤ 종료, (비자·연도·회차) 중복 409 `DUPLICATE_PERIOD`) |
| PUT / DELETE | `/api/admin/periods/{id}` | 수정 / 삭제 |
| GET / POST | `/api/admin/offices` | `{ id, countryId, name, address, phone, websiteUrl, jurisdictions[{code,label}] }` / 등록 (관할 `Region` 코드 배열) |
| PUT | `/api/admin/offices/{id}` | 수정. 같은 나라의 다른 공관과 관할 지역이 겹치면 409 `JURISDICTION_CONFLICT` (OfficeResolver는 지역당 공관 1곳 전제) |
| GET | `/api/admin/task-templates/{id}/impact` | **읽기 전용** 영향 미리보기 `{ openTaskCount, affectedUserCount, closedTaskCount, dueDateChangeCount, documentsToAddCount, documentsToRemoveCount }` |
| POST | `/api/admin/task-templates/{id}/apply` | `{ confirm: true }`(아니면 400) → `{ updatedTasks, addedDocuments, removedDocuments, skippedClosed }`. 한 트랜잭션 |
| GET | `/api/admin/audit-logs?targetType=&page=0&size=30` | `{ items[{ id, adminNickname, action, targetType, targetId, summary, createdAt }], hasNext }` 최신순 |

- **수동 반영 규칙**: 규칙(템플릿) 수정은 신규 등록자에게는 즉시(항상 현재 활성 템플릿으로 생성), 기존 사용자에게는 위 impact → apply로만 반영한다. 대상은 그 템플릿으로 만든 **미완료** 할 일뿐(완료·건너뜀은 그대로). 마감일은 `DueDateCalculator` + `UserTask.reschedule()`로 다시 계산하고 바뀐 비자마다 `TaskScheduleChangedEvent`(알림 정리·재생성), 서류는 프로필 동기화(`syncDocuments`)와 같은 규칙(활성·해당자만 추가, 해당 안 되고 **손대지 않은** 서류만 제거, 제거 전 `DocumentsRemovingEvent`). 템플릿 제목·설명은 `UserTask`가 템플릿을 참조해 수정 즉시 모두에게 보인다. 템플릿을 새로 만들었을 때 기존 비자에 할 일을 소급 생성하지는 않는다.
- **변경 이력**: `AdminAuditLog(admin, action: CREATE/UPDATE/ACTIVATE/DEACTIVATE/DELETE/APPLY, targetType: SOURCE/VISA_TYPE/STAGE/TASK_TEMPLATE/DOCUMENT_TEMPLATE/PERIOD/OFFICE, targetId, summary≤500자)`. 수정은 바뀐 필드만 `title: A → B`로, 80자 넘는 값(본문 등)은 길이만 적는다. 대상이 삭제돼도 이력은 남는다.
- 운영 DB(`ddl-auto: validate`)에는 `admin_audit_log` 테이블과 `document_template.active` 컬럼(boolean, not null, 기본 true)을 먼저 추가해야 한다.

## 패키지 구조

```
com.itteki
├─ global/        config, exception, response, entity
├─ user/ visa/ task/ document/ phrase/ tip/
├─ community/ notification/ source/ admin/
├─ home/          controller, service(홈 조합·뉴스·환율·RefreshingCache), client(네이버·수출입은행 RestClient), config, dto — 테이블 없음
└─ ai/            controller, service, agent(에이전트·AiCallExecutor), client(LlmClient), prompt, config, repository, entity, dto
```

각 도메인은 `controller / service / repository / entity / dto` 5개 레이어로 통일한다.

```
frontend/src
├─ api/          client.ts(ApiResponse 풀기·Bearer 토큰·refresh 재시도), 도메인별 API 함수 (tasks.ts, auth.ts ...)
├─ pages/        라우트 단위 화면 (TimelinePage, LoginPage ...)
└─ components/   공통 컴포넌트 (Layout ...)
```

## 공통 규칙

- 백엔드는 JSON API만 제공한다: `XxxApiController` + `/api/**`. 화면은 모두 React
- 요청 `XxxRequest`, 응답 `XxxResponse`. Entity는 Controller 밖으로 반환하지 않는다
- Entity에 `@Setter` 금지, `BaseTimeEntity` 상속, Enum은 `EnumType.STRING`
- Service는 `@Transactional(readOnly = true)`, 변경 메서드만 `@Transactional`
- 예외는 `BusinessException(ErrorCode)`로 통일, API 응답은 `ApiResponse<T>`
- 다른 모듈의 Repository는 직접 부르지 않고 Service를 통해 접근
- 기한·유효기간 계산은 Java 로직(`DueDateCalculator`)이 맡고, LLM은 설명·첨삭·생성만
- 프롬프트는 `resources/prompts/*.txt`로 관리
- Git: `main` + `feat/...` 브랜치, 커밋 `feat: fix: refactor: docs:`

## 마일스톤

| 단계 | 내용 | 상태 |
|---|---|---|
| M1 기반 | 프로젝트, global, 회원가입·로그인(JWT), ERD | 완료 |
| M2 규칙 데이터 | 할 일·서류 템플릿, 접수 기간 | **공식 값 반영(2026-12-09 조사)** — 공관 관할·2026 접수 기간·서류·입국 후 기한·공식 문서. 공식 기한/권장 일정 구분(`dueRuleOfficial`)·출처(`sourceUrl`) 추가. 확인 불가 항목(대사관 서류 원문, 2027 접수 일정 등)은 `docs/research/` 참고, 운영 전 재확인·관리자 콘솔에서 편집 |
| M3 핵심 로직 | 비자 등록 → 할 일 자동 생성, `DueDateCalculator`, 서류 유효기간 | 완료 |
| M4 화면 | 타임라인, 체크리스트, 일본어 표현, 꿀팁, 프로필 | 완료 |
| M5 알림 | 마감·서류 만료 알림 | 완료 — **홈페이지(인앱) 알림**으로 구현, 메일은 채널 구조만 준비 |
| M6 AI | 비자 Q&A, 첨삭, 일본어 문장 생성 | 완료 — Claude Haiku 5.5, 로컬은 가짜 응답 모드 |
| M7 커뮤니티 | 글·댓글·좋아요·신고, AI 신고 판별 | 완료 |
| 추가 | 관리자 콘솔(대시보드·신고·공식 문서·비자 규칙·변경 이력), 홈 화면(뉴스·환율) | 완료 |
| M8 배포 | MariaDB·운영 설정·CI/CD | 미완 |

## 취업 비자·입사일 기준일

- `BaseDateType.START_DATE`(입사일) 추가. `BaseDates`/`BaseDatesRequest`/`UserVisaResponse.baseDates`에 `startDate` 필드. 날짜 순서 검증: 입사일 ≥ 입국일(둘 다 있을 때).
- `GET /api/visa-types`·사용자 비자 응답의 `baseDateTypes`: 그 비자 종류의 활성 할 일 템플릿(기한 규칙 있는 것)이 쓰는 기준일 종류. 순서는 `DEPARTURE, ENTRY, MOVE_IN, START_DATE, RESIDENCE_EXPIRY`. 프론트는 이 값으로 필요한 입력칸만 보여 준다.
- 비자 `JP_WORK_ENGINEER_HUMANITIES`(취업·기술·인문지식·국제업무) 추가 — 값은 `docs/research/work.md` 기준. `SampleDataLoader`는 이 코드가 없으면(기존 로컬 DB 포함) 한 번만 추가한다.
- 운영 DB(`ddl-auto: validate`)에는 `user_visa.start_date` 컬럼(date, null 허용)을 먼저 추가해야 한다.

```sql
ALTER TABLE user_visa ADD COLUMN start_date DATE NULL;
```

## 공식 기한/권장 일정 · 출처 필드 (M2)

- `task_template.due_rule_official`: 기한 규칙(기준일+일수)이 공식 근거가 있는 기한이면 true, Itteki가 권장하는 일정이면 false(기한 규칙이 없는 템플릿도 false). 타임라인 응답(`UserTaskResponse`)과 관리자 할 일 템플릿 API에 `dueRuleOfficial`로 노출된다.
- `task_template.source_url`: 그 할 일의 근거가 되는 공식 페이지(http/https, ≤500자, null 허용). 응답에는 `sourceUrl`로 나온다.
- 시드(`SampleDataLoader`)는 `docs/research/`의 "확인됨" 값만 단정하고, "부분 확인"은 설명에 "(공식 원문 확인 필요)", "확인 불가"는 넣지 않는다. 기존 로컬 DB는 이미 데이터가 있으면 건너뛰므로 새 시드를 보려면 DB를 비워야 한다.
- 운영 DB(`ddl-auto: validate`)에는 아래 컬럼을 먼저 추가해야 한다.

```sql
ALTER TABLE task_template ADD COLUMN due_rule_official BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE task_template ADD COLUMN source_url VARCHAR(500) NULL;
```

## 워킹홀리데이 접수 일정 가져오기

- local 프로필에서 서버가 뜬 직후(`SampleDataLoader` 이후) `data/wh-schedule.local.json`이 있으면 `ApplicationPeriodImporter`가 읽는다. 경로는 `itteki.application-period-import.path`(비우면 끔). 파일은 git에 올리지 않는다.
- 형식: `{"checkedAt":"2026-12-14T10:04:00+09:00","sourceUrl":"https://www.kr.emb-japan.go.jp/...","periods":[{"year":2027,"round":1,"startDate":"2027-01-18","endDate":"2027-01-22"}]}`
- `JP_WORKING_HOLIDAY`에 없는 (year, round)만 추가한다. 기존 행은 수정·삭제하지 않으므로, 일정이 바뀌면 관리자 콘솔에서 고친다. 관리자가 지운 회차는 파일에 남아 있으면 다음 기동 때 다시 추가된다.
- 검증: https + 호스트 `www.kr.emb-japan.go.jp`, 파일 64KB 이하, 항목 8개 이하, year는 올해~+2, round 1~4, startDate ≤ endDate, startDate 연도는 year 또는 year-1, 기간 31일 이내. 틀린 항목은 WARN 후 건너뛰고, 파일이 잘못돼도 기동은 실패하지 않는다.
- 호스트 검증은 파일에 적힌 주소만 확인하는 것이라 날짜가 맞다는 보장은 아니다. 추가된 행의 note대로 공식 페이지와 대조한다.
- 서버를 켠 뒤 파일이 바뀌면 다음 기동 때 반영된다.
