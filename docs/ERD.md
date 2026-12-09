# VisaMate ERD

모든 테이블은 `id`(BIGINT, AUTO_INCREMENT)와 `created_at`, `updated_at`(BaseTimeEntity)을 가진다. 아래 다이어그램에서는 생략했다.
Enum 컬럼은 문자열(`EnumType.STRING`)로 저장한다.

## 1. 핵심: 회원 · 비자 · 할 일 · 서류

```mermaid
erDiagram
    users ||--o| user_profile : "1:1 (PK 공유)"
    users ||--o{ refresh_token : "로그인(기기)별"
    users ||--o{ user_visa : "등록"
    country ||--o{ visa_type : ""
    country ||--o{ office : ""
    office ||--o{ office_jurisdiction : "관할 지역 (값 타입)"
    visa_type ||--o{ stage : ""
    visa_type ||--o{ application_period : ""
    visa_type ||--o{ task_template : ""
    stage ||--o{ task_template : ""
    task_template ||--o{ document_template : ""
    visa_type ||--o{ user_visa : ""
    office |o--o{ user_visa : "관할 공관"
    user_visa ||--o{ user_task : "자동 생성"
    task_template ||--o{ user_task : ""
    user_task ||--o{ user_document : "cascade"
    document_template ||--o{ user_document : ""

    users {
        string email UK
        string password
        string nickname
        enum role
        datetime withdrawn_at "탈퇴 시 익명화"
    }
    refresh_token {
        bigint user_id FK
        string token_hash UK "SHA-256"
        string family_id
        datetime expires_at
        datetime revoked_at
    }
    user_profile {
        bigint user_id PK,FK
        date birth_date
        enum residence_region
        enum military_status
    }
    office_jurisdiction {
        bigint office_id FK
        enum region
    }
    application_period {
        int application_year
        int round_no
        date start_date
        date end_date
    }
    task_template {
        string title
        enum base_date_type "DEPARTURE / ENTRY / MOVE_IN"
        int offset_days
        boolean due_rule_official "공식 근거 있는 기한이면 true, 권장 일정이면 false"
        string source_url "공식 페이지(http/https), nullable"
        int sort_order
        boolean active
    }
    document_template {
        string name
        int validity_days
        string form_version
        enum applicant_condition
        boolean required
        boolean active "비활성이면 신규 생성·동기화에서 제외"
    }
    user_visa {
        enum status
        date departure_date "임베디드 BaseDates"
        date entry_date
        date move_in_date
        date residence_expiry_date
        date start_date "입사일, null 허용"
    }
    user_task {
        enum status
        date due_date "null = 미정"
        datetime completed_at
    }
    user_document {
        enum status
        date issued_date
        string stored_file_path
    }
```

## 2. 부가 기능: 표현 · 꿀팁 · 커뮤니티 · 알림 · 출처 · AI

```mermaid
erDiagram
    task_template |o--o{ phrase : "관련 할 일"
    users ||--o{ user_phrase : "즐겨찾기"
    phrase ||--o{ user_phrase : ""
    task_template ||--o{ tip : ""

    users ||--o{ post : "작성"
    post ||--o{ comments : ""
    comments |o--o{ comments : "대댓글 (parent)"
    post ||--o{ post_like : ""
    users ||--o{ post_like : ""
    users ||--o{ report : "신고"
    users ||--o{ admin_audit_log : "관리자 변경 이력"

    users ||--o{ notification : ""
    user_visa |o--o{ notification : "이동 링크"
    user_task |o--o{ notification : "ON DELETE SET NULL"
    user_document |o--o{ notification : "ON DELETE SET NULL"

    visa_type |o--o{ official_source : ""

    users ||--o{ chat_history : ""
    users ||--o{ writing_draft : ""
    user_visa |o--o{ writing_draft : ""
    users |o--o{ ai_call_log : ""

    official_source {
        string title
        string url
        text content "Q&A 근거 본문"
        bool active
    }
    chat_history {
        enum agent_type "VISA_QNA"
        string question
        text answer
        bool answerable
        text sources_json "[{id,title,url}]"
    }
    writing_draft {
        enum writing_type "REASON_LETTER / ACTIVITY_PLAN"
        text content
        text feedback_json "null = 첨삭 전·수정 후"
        int revision
    }
    ai_call_log {
        enum agent_type
        string model "fake = 가짜 클라이언트"
        date usage_date "Asia/Seoul, 일일 한도 기준"
        int input_tokens
        int output_tokens
        int cache_read_tokens
        int cache_creation_tokens
        int attempts "파싱 재시도 포함"
        bigint latency_ms
        bool success
        string error_message "IN_PROGRESS / REFUSAL / INVALID_RESPONSE / API_ERROR ..."
    }
    ai_phrase_cache {
        string cache_key "SHA-256, UK (cache_key, model)"
        string situation "정규화한 상황"
        string japanese
        string reading
        string korean
        string note
        string model
    }

    post {
        enum category "FREE / QNA / REVIEW / HOUSING / JOB"
        string title
        text content
        enum status "ACTIVE / HIDDEN / DELETED"
        int view_count "반정규화, 벌크 update"
        int like_count
        int comment_count
        datetime edited_at "작성자 수정 시각"
    }
    comments {
        bigint parent_id "null = 최상위, 1단계만"
        string content
        boolean deleted "소프트 삭제"
        boolean hidden "신고 누적·관리자 숨김"
    }
    admin_audit_log {
        bigint admin_id
        enum action "CREATE / UPDATE / ACTIVATE / DEACTIVATE / DELETE / APPLY"
        enum target_type "SOURCE / VISA_TYPE / STAGE / TASK_TEMPLATE / DOCUMENT_TEMPLATE / PERIOD / OFFICE"
        bigint target_id "FK 아님 (대상이 지워져도 이력 유지)"
        string summary "바뀐 필드 요약, 500자"
    }
    report {
        enum target_type "POST / COMMENT"
        bigint target_id "FK 아님"
        enum reason "SPAM / ABUSE / ADULT / FALSE_INFO / ETC"
        enum status "PENDING / ACCEPTED / REJECTED"
        string ai_summary "ModerationAgent"
        datetime processed_at
    }
    notification {
        enum type "DUE_IN_7_DAYS / DUE_TOMORROW / OVERDUE / DOCUMENT_EXPIRING"
        enum channel "IN_APP / EMAIL (지금은 IN_APP만 생성)"
        string title
        string message
        datetime read_at "null = 안 읽음"
        string dedup_key "UK (channel, dedup_key)"
    }
```

## 3. 설계 결정

| 결정 | 이유 |
|---|---|
| `*Template`과 `User*` 분리 | 공통 규칙은 관리자가 고치고, 사용자 데이터는 생성 시점의 규칙으로 만든다 (설계 원칙 2) |
| 모든 `@ManyToOne`은 `LAZY` | 기본값 EAGER는 예측 못 한 조인·N+1을 만든다. 필요한 곳만 fetch join / `@EntityGraph` |
| `UserProfile`은 `@MapsId`로 PK 공유, User에서 역방향 매핑 없음 | OneToOne 비주인 쪽은 LAZY가 안 되어 User 조회마다 프로필 쿼리가 나간다 |
| `UserVisa`의 기준일은 `@Embeddable BaseDates` | 세 날짜가 항상 함께 다뤄지는 값. `equals`로 "바뀌었는지"를 판단해 재계산 여부 결정 |
| `UserTask` → `UserDocument`만 양방향 + `cascade ALL, orphanRemoval` | 서류는 할 일과 생명주기가 같은 애그리거트. 할 일 생성 시 서류까지 한 번에 저장 |
| `UserVisa`는 `UserTask` 컬렉션을 갖지 않음 | task → visa 단방향만 두어 모듈 의존 순환을 줄인다. 조회는 `UserTaskRepository` |
| `Office` 관할 지역은 `@ElementCollection` | 독립 생명주기가 없는 값 목록 |
| `UserPhrase`, `PostLike`는 연결 엔티티 + 유니크 제약 | `@ManyToMany`는 컬럼 추가가 어렵고, 중복 방지를 DB에서 보장 |
| `Report`는 `(target_type, target_id)` | 대상이 게시글·댓글 두 종류라 FK 하나로 표현할 수 없다 |
| `Post`의 카운트는 반정규화 + 벌크 update | 목록 조회 시 COUNT 쿼리를 피하고, 동시 요청의 갱신 손실을 막는다 |
| `document_template.active` | 규칙을 삭제하지 않고 비활성화 (이미 만든 `user_document`가 참조). 신규 생성·동기화·체크리스트에서만 제외 |
| `admin_audit_log`의 대상은 `(target_type, target_id)` | 대상이 여러 테이블이고 삭제돼도 이력은 남겨야 한다 |
| 게시글·댓글은 소프트 삭제 | 대댓글·신고 이력이 원글을 참조한다 |
| 신고 자동 숨김은 서로 다른 신고자의 PENDING 신고 3건 (`CommunityPolicy`) | 한 사람이 반복해 숨길 수 없고(유니크 제약), 관리자가 복구(REJECTED)한 뒤에는 새로 쌓인 신고만 센다 |
| `Post.edited_at`을 `updated_at`과 따로 둠 | 숨김·복구도 `updated_at`을 바꾸므로 "수정됨" 표시는 작성자 수정 시각으로 판단 |
| `users`, `comments`, `application_year`, `round_no`, `applicant_condition` | DB 예약어(`user`, `year`, `condition` 등) 회피 |
| 알림은 `(channel, dedup_key)` 유니크 + 생성 전 존재 확인 | 매일 9시·앱 시작·일정 변경 때 여러 번 돌아도 같은 알림이 한 번만 생긴다. 예: `TASK:{taskId}:D7:{dueDate}`, `DOC:{docId}:EXPIRING:{expiresOn}` |
| 알림 생성·정리는 task·document 이벤트로 | notification이 task·document 엔티티를 참조하므로 반대 방향 호출은 순환. `TaskScheduleChangedEvent`·`TaskClosedEvent`·`DocumentStatusChangedEvent`·`DocumentsRemovingEvent`를 동기 리스너가 같은 트랜잭션에서 처리 |
| 알림의 서류·할 일 링크는 끊고 알림은 유지 | 프로필 동기화로 서류가 지워져도 사용자가 본 알림 이력은 남긴다. 삭제 직전 이벤트로 링크를 끊고, FK도 `ON DELETE SET NULL` |
| AI 호출은 요청 1건 = `ai_call_log` 1행, LLM 호출 전에 예약 insert | 동시 요청도 한도에 잡히게. `users` 행 비관적 락 안에서 count → insert. 파싱 재시도는 같은 행에 토큰 합산 |
| `ai_call_log.usage_date` 별도 컬럼 | `created_at`은 서버 시간대를 따르므로 Asia/Seoul "오늘"을 `Clock`으로 정해 저장 |
| `ai_phrase_cache`는 사용자 없는 공용 캐시, `(cache_key, model)` 유니크 | 같은 상황은 누가 물어도 같은 답 → 비용 절감. 모델별로 나눠 fake 응답이 실제 모드에 섞이지 않게 |
| `chat_history`·`writing_draft`에 LLM 원문 대신 정리된 JSON 저장 | 화면 응답 형태 그대로 재사용, 사용자 입력은 로그(`ai_call_log`)에 남기지 않음 |
| ID 전략 `IDENTITY` | MySQL AUTO_INCREMENT와 맞춤. 단 Hibernate의 JDBC 배치 insert가 꺼지므로, 대량 생성이 느려지면 다시 검토 |

## 4. 주요 조회와 쿼리

| 화면·기능 | 메서드 | 방식 |
|---|---|---|
| 타임라인 | `UserTaskRepository.findTimeline` | 할 일 + 템플릿 + 단계 + 서류 + 서류 템플릿 fetch join, 쿼리 1번 |
| 할 일 자동 생성 | `TaskTemplateRepository.findActiveByVisaTypeId` + `DocumentTemplateRepository.findByTaskTemplateIds` | 템플릿별 반복 조회 대신 IN 쿼리 |
| 기준일 변경 | `UserTaskRepository.findOpenByUserVisaId` → `reschedule()` | 변경 감지로 update |
| 알림 생성 | `UserTaskRepository.findOpenDueOn` + `UserDocumentRepository.findWithValidityIssuedOn` | 할 일+비자+사용자+비자 종류+템플릿 / 서류+템플릿+할 일+비자+사용자 fetch join, 마감일·발급일 IN |
| 알림 중복 확인 | `NotificationRepository.findExistingDedupKeys` | dedup_key IN 1번 |
| 알림 정리 | `NotificationRepository.deleteUnreadByTaskIds` / `deleteUnreadByDocumentIds` | 안 읽은 것만 벌크 delete (컨텍스트는 비우지 않음) |
| 알림함 | `NotificationRepository.findByUserIdAndChannel` | Slice(COUNT 없음), `created_at desc, id desc`, 인덱스 `(user_id, created_at)` |
| 모두 읽음 | `NotificationRepository.markAllRead` | 벌크 update + `clearAutomatically`, 인덱스 `(user_id, read_at)` |
| 관할 공관 | `OfficeRepository.findByCountryAndRegion` | 값 타입 컬렉션 join |
| 내 비자 목록 | `UserVisaRepository.findByUserIdOrderByCreatedAtDesc` | `@EntityGraph` |
| 홈 요약 | `UserVisaRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc` + `UserTaskRepository.findTimeline` | 최근 비자 `@EntityGraph`(종류·국가) 1번 + 타임라인 fetch join 1번, 집계·D-day는 Java |
| 오늘의 표현 | `PhraseRepository.findAllIdsOrderById` → `findById` + 즐겨찾기 exists | id만 조회 후 `epochDay % 개수`번째 1건 |
| 홈 인기글 | `PostRepository.findPopularSince` (+ 모자라면 `findLatestByStatus`) | `order by likeCount*2 + commentCount desc, createdAt desc` + 페이지 크기 제한, 작성자 로딩 없음 |

> 홈 화면의 뉴스(네이버)·환율(수출입은행)은 DB에 저장하지 않는다 — 서버 메모리 캐시만 쓴다(README "홈 화면").
