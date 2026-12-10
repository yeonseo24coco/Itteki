# Itteki 🇯🇵

**いってきます(다녀오겠습니다)** — 일본으로 떠나는 길을 한 장의 탑승권처럼.

> 일본 비자(워킹홀리데이·유학·취업 등)를 준비하는 한국인을 위한 **신청 → 출국 → 정착 → 귀국** 올인원 도우미.
> 비자를 등록하면 **할 일·서류·마감일**을 자동으로 만들어 주고, AI 도우미와 커뮤니티가 함께합니다.

![Java](https://img.shields.io/badge/Java-17-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F) ![React](https://img.shields.io/badge/React-19-61DAFB) ![TypeScript](https://img.shields.io/badge/TypeScript-5-3178C6) ![Tests](https://img.shields.io/badge/tests-174%20passing-brightgreen)

![Itteki 첫 화면](docs/images/landing.jpg)

## 화면

| 홈 (남은 날 · 탑승권 · 서류 도장) | 모바일 홈 |
|---|---|
| ![홈](docs/images/home.jpg) | <img src="docs/images/home-mobile.jpg" alt="모바일 홈" width="260"> |

| 타임라인 (공식 기한 / 권장 일정) | 상황별 일본어 표현 |
|---|---|
| ![타임라인](docs/images/timeline.jpg) | ![일본어 표현](docs/images/phrases.jpg) |

| AI 비자 Q&A (근거 문서 + 출처) | 커뮤니티 |
|---|---|
| ![AI Q&A](docs/images/ai-qna.jpg) | ![커뮤니티](docs/images/community.jpg) |

| 관리자 대시보드 | 비자 규칙 편집 |
|---|---|
| ![관리자 대시보드](docs/images/admin-dashboard.jpg) | ![비자 규칙](docs/images/admin-rules.jpg) |

> 비자 규칙·서류·공식 문서는 공식 출처로 조사한 값이지만, 일본어 표현·꿀팁·커뮤니티 글·뉴스는 **개발용 샘플**입니다. 아래 [현재 상태](#현재-상태와-한계)를 참고하세요.

## 주요 기능

**내 비자 준비**
- **비자 등록 → 할 일 자동 생성**: 비자 종류와 출국일 등 기준일만 입력하면 단계별 할 일과 마감일이 만들어집니다. 기준일을 바꾸면 미완료 할 일의 마감일이 다시 계산됩니다.
- **서류 체크리스트**: 서류별 준비 상태·발급일·**유효기간 경고**, 병역·거주지 같은 프로필에 맞는 서류만 표시(프로필이 바뀌면 자동 반영).
- **마감 알림**: 마감 7일 전·하루 전·지남, 서류 유효기간 임박을 홈페이지 알림(종 아이콘)으로 안내합니다.
- **일본어 표현·꿀팁**: 구청·은행·휴대폰 등 상황별 표현 카드(읽기·듣기·즐겨찾기)와 할 일별 꿀팁.

**AI 도우미** (Claude Haiku 5.5)
- **비자 Q&A**: 등록된 공식 문서만 근거로 답하고 출처를 함께 보여 줍니다. 근거가 없으면 모른다고 답합니다.
- **이유서·계획서 첨삭**, **상황별 일본어 문장 만들기**.

**커뮤니티**: 게시글·댓글·좋아요·신고. 신고가 3건 쌓이면 자동 숨김, 신고된 글은 AI가 판별을 요약해 관리자에게 보여 줍니다.

**관리자 콘솔**: 대시보드(가입자·AI 사용량·추정 비용), 신고 처리, 공식 문서·비자 규칙(할 일·서류·접수 기간·공관) 편집, **기존 사용자에게 수동 반영**(영향 미리보기), 변경 이력.

**홈 화면 (일본 여행 컨셉)**: 출국까지 남은 날, **탑승권**(비자·출국일·현재 단계·다음 할 일), 준비한 서류에 `済`가 찍히는 **서류 도장**, 오늘의 일본어, 엔화 환율(한국수출입은행), 한·일 뉴스, 커뮤니티 인기글.

**그 밖에**: 404·화면 오류 페이지, 워킹홀리데이 접수 일정 파일(`data/wh-schedule.local.json`)을 서버 시작 시 없는 회차만 가져오기.

## 설계 포인트

- **비자 종류는 코드가 아니라 데이터**입니다. `VisaType` + 템플릿(단계·할 일·서류)으로 워킹홀리데이, 유학 등을 같은 코드로 지원합니다.
- **날짜·기한 계산은 Java 규칙 로직**(`DueDateCalculator`)이 하고, LLM은 설명·첨삭·생성만 합니다.
- **공통 규칙(`*Template`)과 사용자 데이터(`User*`)를 분리**해, 규칙을 고쳐도 기존 사용자에게는 관리자가 확인한 뒤에만 반영합니다.
- **JPA 활용**: 애그리거트(cascade·orphanRemoval), 임베디드 값 타입, `@MapsId` 1:1, fetch join/`@EntityGraph`로 N+1 제거, 변경 감지, 벌크 쿼리, 값 타입 컬렉션.
- **모듈 간 의존은 단방향**으로 유지하고, 모듈을 가로지르는 반응(프로필 변경 → 서류·공관 동기화, 일정 변경 → 알림 갱신, 신고 → AI 판별)은 **Spring 이벤트**로 연결합니다.

```mermaid
flowchart LR
    B[브라우저<br/>React SPA] -->|REST · JWT| C[Controller<br/>/api/**]
    C --> S[Service<br/>도메인 로직]
    S --> R[Repository<br/>Spring Data JPA]
    R --> D[(MariaDB<br/>H2 기본·테스트)]
    S -. 이벤트 .-> S
    S --> AI[ai 모듈<br/>Claude Haiku 5.5]
    S --> H[home 모듈<br/>네이버 뉴스 · 수출입은행]
    SCH[[@Scheduled<br/>알림 생성 · 캐시 갱신]] --> S
```

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| 백엔드 | Java 17, Spring Boot 3.5, Spring Data JPA(Hibernate), Spring Security(OAuth2 Resource Server) |
| 프론트엔드 | React 19, TypeScript, Vite, React Router 7 |
| DB | MariaDB, H2(기본 로컬·테스트) |
| 인증 | JWT(HS256) — access 15분(메모리) + refresh 14일(httpOnly 쿠키, 회전·재사용 감지) |
| AI | Claude Haiku 5.5, 공식 `anthropic-java` SDK (`ai` 패키지 안에서만 호출) |
| 테스트 | JUnit 5, MockMvc, `@DataJpaTest` — 174개 |
| 빌드 | Gradle 8 (Wrapper 포함) |

## 빠른 시작

**필요**: JDK 17+, Node.js 20+

```bash
# 1) 백엔드 — local 프로필, H2 인메모리 DB (설정 없이 바로 실행)
./gradlew bootRun

# 2) 프론트엔드 — Vite가 /api 를 8080으로 프록시
cd frontend
npm install
npm run dev        # http://localhost:5173
```

- 서버가 뜨면 **데모 계정**(`demo@itteki.test`, 관리자 `admin@itteki.test`)과 샘플 데이터가 자동으로 만들어집니다. 비밀번호는 저장소에 없고, 계정을 만들 때 무작위로 정해 콘솔 로그와 `.demo-credentials.local` 파일(git 제외)에 남깁니다. H2는 서버를 켤 때마다, MariaDB는 처음 만들 때 한 번 정해집니다. 고정하려면 `DEMO_USER_PASSWORD`, `DEMO_ADMIN_PASSWORD` 환경변수를 지정하세요.
- 외부 API 키 없이도 동작합니다 — AI는 **가짜 응답 모드**, 뉴스·환율은 **샘플 표시**입니다.

```bash
./gradlew test                       # 백엔드 테스트 174개
cd frontend && npm run build         # 타입 검사 + 프로덕션 빌드
```

**배포 빌드**(React 결과물을 jar에 포함): `cd frontend && npm run build` → `./gradlew bootJar`

**MariaDB로 실행하기**: DB와 계정을 만든 뒤 `.env`에 `DB_URL=jdbc:mariadb://localhost:3306/itteki`, `DB_USERNAME`, `DB_PASSWORD`를 넣고 서버를 재시작합니다. 비워 두면 H2로 실행됩니다.

## 환경변수

전체 목록과 설명은 [`.env.example`](.env.example)을 참고하세요. 실제 값은 저장소에 올리지 않습니다.

**로컬에서 실제 데이터(뉴스·환율 등)를 연결하는 방법**: `.env.example`을 프로젝트 루트에 `.env`로 복사해 필요한 키만 채우고 서버를 **재시작**하면 됩니다. local 프로필은 시작할 때 `.env`를 자동으로 읽고(`.gitignore` 대상), 실제 환경변수가 있으면 그쪽이 우선합니다. 운영은 `.env`를 읽지 않고 서버 환경변수만 씁니다.

| 변수 | 용도 | 없을 때 |
|---|---|---|
| `JWT_SECRET` | JWT 서명 키(Base64, 32바이트 이상) | 로컬: 임시 키 자동 생성 / **운영: 기동 실패** |
| `ANTHROPIC_API_KEY`, `ITTEKI_AI_MODE=anthropic` | 실제 Claude 호출 | 로컬은 가짜 응답 |
| `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET` | 홈 뉴스 (아래 한계 참고) | `[샘플]` 뉴스 |
| `EXIM_AUTH_KEY` | 엔화 환율 | 샘플 환율 |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MariaDB 접속 정보 | 비우면 로컬은 H2 |
| `ADMIN_EMAIL` | 운영 최초 관리자 승격(가입된 계정) | — |
| `ALLOWED_ORIGINS` | 다른 출처에서 프론트를 서비스할 때만 | 같은 출처 |

## 보안과 비용 설계

- **JWT 무상태 인증**: access token은 JS 메모리에만 두어 XSS로 탈취하기 어렵고, refresh token은 httpOnly 쿠키 + DB에는 해시만 저장하며 사용할 때마다 회전합니다. 이미 쓴 refresh가 다시 오면 탈취로 보고 그 계열 전체를 폐기합니다.
- **쿠키를 쓰는 인증 엔드포인트**는 `SameSite=Strict` + `Origin` 검사로 CSRF를 막고, CSP·`X-Content-Type-Options` 등 보안 헤더를 적용합니다.
- **비밀번호 변경** 시 다른 기기를 로그아웃시키고, **회원 탈퇴**는 개인정보를 익명화합니다.
- **AI 비용 통제**: 로컬·테스트는 가짜 LLM(호출 0회), 사용자별 일일 호출 한도, 낮은 effort와 짧은 `max_tokens`, 프롬프트 캐싱, 같은 요청의 DB 캐시, 호출마다 토큰·시간 기록(`AiCallLog`). 신고 판별은 신고된 글에만 대상당 1회 호출합니다.
- **AI 입력은 데이터로만** 취급하고(프롬프트 주입 방어), 응답은 텍스트로만 렌더링합니다. 비밀 값(키·비밀번호)은 저장소에 두지 않습니다.

## 프로젝트 구조

```
itteki/
├─ src/main/java/com/itteki/
│  ├─ global/      설정·예외·공통 응답·보안(JWT)·초기 데이터(local 전용)
│  ├─ user/ visa/ task/ document/ phrase/ tip/        핵심 도메인
│  ├─ notification/ community/ source/ admin/          알림·커뮤니티·공식 문서·관리자
│  ├─ ai/          Claude 연동(에이전트·프롬프트·호출 기록·비용 통제)
│  └─ home/        홈 화면 조합 + 외부 연동(뉴스·환율)
├─ src/main/resources/   설정(application*.yml), AI 프롬프트(prompts/*.txt)
├─ src/test/java/        통합·단위 테스트
├─ frontend/             React 앱 (api/ · pages/ · components/ · auth/)
└─ docs/                 ERD, 개발 노트, 화면 캡처
```

각 도메인은 `controller / service / repository / entity / dto` 5개 레이어로 통일합니다.

## 현재 상태와 한계

- **비자 규칙은 공식 출처로 조사한 값을 반영했습니다(2026-12-09 확인).** 워킹홀리데이·유학·취업 비자의 공관 관할(세종은 공식 열거에 없어 관할 미정), 워킹홀리데이 2026년 접수 기간, 서류 목록, 입국 후 절차 기한, 공식 문서(AI 답변 근거)가 대상입니다. 값마다 출처 URL과 신뢰도는 [`docs/research/`](docs/research/)에 있습니다.
- **공식 기한과 권장 일정을 구분합니다.** 할 일 템플릿의 `dueRuleOfficial`이 true면 공식 근거가 있는 기한(전입신고 14일 이내 등), false면 Itteki가 권장하는 일정(출국 N일 전 준비 등)입니다. 공식 기한에는 `sourceUrl`(공식 페이지)이 붙습니다.
- 공식 원문을 확인하지 못한 항목(대사관 서류 원문, 자금 기준, 병역 서류, 2027년 접수 일정, 탈퇴일시금 기산점, 취업 비자 급여·학력 기준 등)은 데이터에 단정해서 넣지 않았거나 설명에 "공식 원문 확인 필요"로 표시했습니다. 목록은 `docs/research/`의 "불확실·추가 확인 필요"를 참고하세요. 정책은 바뀔 수 있어 운영 전 다시 확인해야 합니다.
- ⚠️ **일본어 표현·꿀팁·커뮤니티 샘플 글·뉴스는 아직 `[샘플]` 예시 데이터입니다.**
- 실제 AI 호출과 환율은 키를 설정하면 동작하고, 없으면 가짜 응답·샘플 환율입니다.
- **뉴스 연동은 수정이 필요합니다.** 네이버 검색 API가 NAVER API HUB(네이버 클라우드)로 옮겨져, 현재 코드(`openapi.naver.com`)는 새로 발급한 키로 동작하지 않습니다.
- 알림은 홈페이지(인앱) 알림만 구현했고, 메일 발송은 채널 구조만 열어 두었습니다.
- 파일 업로드(서류 스캔본), 배포 파이프라인(Docker·CI)은 아직 없습니다.

## 문서

- [ERD와 설계 결정](docs/ERD.md)
- [개발 노트](docs/DEVELOPMENT.md) — 인증·AI·커뮤니티·홈·관리자 상세 규칙과 API 표
