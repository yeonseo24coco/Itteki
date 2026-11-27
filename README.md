# VisaMate

한국인의 일본 체류(워킹홀리데이 → 취업 → 유학)를 신청부터 귀국까지 일정·서류·일본어 표현으로 지원하는 서비스입니다.

## 구조

```
visamate/
├─ backend/    Spring Boot 4 (Java 17, Gradle) · REST API /api/v1
├─ frontend/   pnpm workspace
│  ├─ apps/web          React + TypeScript (Vite)
│  └─ packages/shared   웹·앱 공용 API 클라이언트와 타입
├─ docker-compose.yml   로컬 MySQL 8.4
└─ .github/workflows/   CI (백엔드 테스트, 프론트 타입체크·린트·빌드)
```

## 로컬 실행

필요: Java 17, Node 24, Docker(로컬 MySQL용)

```bash
cp .env.example .env
docker compose up -d
```

백엔드 (http://localhost:8080, Swagger: /swagger-ui.html)

```bash
cd backend && ./gradlew bootRun
```

프론트엔드 (http://localhost:5173, `/api`는 8080으로 프록시)

```bash
corepack enable pnpm
cd frontend && pnpm install && pnpm dev
```

## 테스트

```bash
cd backend && ./gradlew test
```

```bash
cd frontend && pnpm -r typecheck && pnpm -r lint && pnpm -r build
```

백엔드 테스트는 Docker 없이 H2(MySQL 모드)로 돌아갑니다.

## 규칙

- API 응답은 `ApiResponse<T> = { success, data, error }`, 오류는 `BusinessException(ErrorCode)`.
- DB 스키마는 Flyway(`backend/src/main/resources/db/migration`)로만 바꿉니다.
- "오늘"은 주입된 `Clock`(Asia/Seoul)으로만 얻습니다.
- 비밀값은 환경변수로만 주입하고 `.env`는 커밋하지 않습니다.
- 커밋 메시지: `feat:` `fix:` `refactor:` `docs:` `chore:`
