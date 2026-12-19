# mapmeet-api

지도 기반 모임 앱 백엔드 (프로토타입).

## 구성

| 항목 | 버전 |
|---|---|
| Java | 21 |
| Spring Boot | 4.2.0 (Spring MVC, Security, Validation, Actuator) |
| 빌드 | Gradle 9.6.1 (Groovy DSL, wrapper 포함) |
| DB | MySQL 8.4, Spring Data JPA (Hibernate 7, Hibernate Spatial) |
| 마이그레이션 | Flyway (`src/main/resources/db/migration`) |
| 쿼리 | Querydsl 7.8 (OpenFeign 포크) |
| 인증 | JWT (JJWT 0.13.0), 비밀번호 bcrypt |
| 테스트 | JUnit 5, Testcontainers (MySQL 8.4) |

Querydsl은 원본(`com.querydsl` 5.x)이 유지보수가 멈춰 Spring Boot 4의 Hibernate 7과 맞지 않으므로, 같은 API를 이어서 관리하는 OpenFeign 포크(`io.github.openfeign.querydsl`)를 쓴다. 코드 생성기(`querydsl-apt`)가 7.8까지만 배포되어 있어 런타임도 7.8에 맞췄다.

## 로컬 실행

사전 준비: JDK 21, Docker Desktop.

```powershell
docker compose up -d
```

```powershell
.\gradlew.bat bootRun
```

- 앱에는 기본 프로필이 없고, 활성 프로필 없이 띄우면 시작하지 않는다. 운영에서는 `SPRING_PROFILES_ACTIVE`로 지정한다. `bootRun`만 프로필을 안 주면 `local`로 띄우고, 테스트는 하네스(`IntegrationTestSupport`, `RepositoryTestSupport`)가 `local`을 지정한다.
- DB 접속 정보는 `compose.yaml`과 같은 값이 기본값이고, 환경 변수 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`로 바꿀 수 있다.
- JWT 비밀키는 `application-local.yml`에 로컬 전용 값이 들어 있다. 운영에서는 반드시 환경 변수 `JWT_SECRET`(Base64, 256비트 이상)으로 넣는다.
- CI 해시 비밀키도 같다. 운영에서는 환경 변수 `CI_HASH_SECRET`으로 넣고, 한 번 정하면 바꾸지 않는다 (바꾸면 기존 회원·재가입 제한과 비교할 수 없다).
- 8080 포트를 이미 다른 프로그램이 쓰고 있으면 포트를 바꿔 실행한다: `.\gradlew.bat bootRun --args='--server.port=8090'`

확인:

| 요청 | 기대 결과 |
|---|---|
| `GET /actuator/health` | `{"status":"UP"}` |
| `GET /api/categories` | 카테고리 4개 (로그인 불필요) |
| 그 밖의 `/api/**` | 토큰 없으면 401 |

## API

### 응답 형식

성공 응답은 모두 `data` 아래에 담긴다. 단건은 객체, 목록은 배열이다.

```json
{"data": {"memberId": 1}}
{"data": [{"id": 1, "code": "FOOD", "name": "맛집"}]}
```

페이징 목록은 `data` 옆에 `page`가 붙는다. 기본은 다음 페이지가 있는지(`hasNext`)만 알린다. 전체 개수(`totalElements`)는 페이지 번호 버튼처럼 꼭 필요한 화면의 API에만 붙는다 (count 쿼리가 한 번 더 들기 때문).

```json
{"data": [...], "page": {"number": 2, "size": 20, "hasNext": true}}
{"data": [...], "page": {"number": 2, "size": 20, "hasNext": true, "totalElements": 734}}
```

목록 API의 페이징은 쿼리 파라미터 `page`(1부터, 기본 1)와 `size`(기본 20, 최대 100)로 한다. 범위를 벗어나면 `VALIDATION_FAILED` 400, 숫자가 아니면 `INVALID_REQUEST` 400이다. `page.number`도 1부터 센다.

오류 응답은 모두 `error` 아래에 담긴다. 입력값 오류(`VALIDATION_FAILED`)는 `fieldErrors`가 붙는다. 성공·실패는 HTTP 상태 코드로 판단한다 (`data` / `error` 키는 상태 코드와 항상 짝이 맞는다).

```json
{"error": {"code": "VALIDATION_FAILED", "message": "입력값을 다시 확인해 주세요.", "fieldErrors": [{"field": "size", "message": "size는 1부터 100 사이여야 합니다."}]}}
```

| 상태 | code | 언제 |
|---|---|---|
| 400 | `INVALID_REQUEST`, `VALIDATION_FAILED` | 본문·파라미터를 읽을 수 없음 / 입력값 규칙 위반 |
| 401 | `UNAUTHORIZED` | 토큰이 없거나 잘못됨 |
| 403 | `ACCESS_DENIED` | 권한 없음 |
| 404 | `NOT_FOUND` | 없는 주소 |
| 405 | `METHOD_NOT_ALLOWED` | 받지 않는 HTTP 메서드 |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | JSON이 아닌 본문 |
| 500 | `INTERNAL_ERROR` | 예상 못 한 오류 (내부 메시지는 응답에 드러내지 않음) |

### 회원가입

1. `POST /api/auth/identity-verifications/mock` (프로토타입용 가짜 본인인증)
   `{"realName", "gender": "MALE|FEMALE", "birthDate": "1995-03-15", "phoneNumber": "01012345678"}` → `201 {"data": {"identityVerificationId"}}`
   같은 휴대폰 번호는 같은 사람(같은 CI)으로 본다. 결과는 메모리에만 있어 서버를 다시 켜면 사라진다.
2. `POST /api/auth/signup`
   `{"identityVerificationId", "email", "password", "nickname", "agreements": ["TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE", "MARKETING"]}` → `201 {"data": {"memberId"}}`
   실명·성별·생년월일·CI는 본인인증 결과에서만 가져온다. 본인인증 후 10분 안에 가입해야 한다. 가입에 실패하면(중복 등) 같은 인증 ID로 다시 시도할 수 있고, 가입에 성공한 인증 ID는 CI 중복으로 다시 쓸 수 없다.
   `agreements`는 동의한 항목이다. `MARKETING`만 선택이고, 항목마다 약관 버전과 동의 시각을 `member_agreement`에 남긴다.

| 규칙 | 오류 코드 |
|---|---|
| 본인인증 ID가 없음 | `IDENTITY_VERIFICATION_NOT_FOUND` 400 |
| 본인인증 후 10분이 지남 | `IDENTITY_VERIFICATION_EXPIRED` 400 |
| 필수 약관 4개 중 하나라도 동의하지 않음 | `REQUIRED_AGREEMENT_MISSING` 400 |
| 이메일 형식이 아니거나 255자 초과 | `VALIDATION_FAILED` 400 |
| 만 19세 미만 (생일 당일부터 가입 가능, 2월 29일생은 평년에 3월 1일부터) | `UNDERAGE` 403 |
| 재가입 제한 기간 (`rejoin_restriction.expires_at` 전) | `REJOIN_RESTRICTED` 403 |
| 같은 본인인증(CI)으로 이미 가입 | `ALREADY_REGISTERED` 409 |
| 이메일·닉네임 중복 (대소문자 구분 없음) | `DUPLICATE_EMAIL` / `DUPLICATE_NICKNAME` 409 |
| 비밀번호 8~64자, 영문+숫자 필수, 공백·한글 불가 | `VALIDATION_FAILED` 400 |
| 비밀번호가 이메일과 같음 | `PASSWORD_SAME_AS_EMAIL` 400 |
| 닉네임 2~12자, 한글·영문·숫자 | `VALIDATION_FAILED` 400 |

이메일은 앞뒤 공백을 지우고 소문자로 저장한다.

## 테스트

```powershell
.\gradlew.bat build
```

`build`는 포맷 검사, 컴파일, 전체 테스트를 한 번에 돈다. Testcontainers가 MySQL 8.4 컨테이너를 띄워 실제 DB로 검증하므로 Docker Desktop이 켜져 있어야 한다. 컨테이너는 JVM당 하나만 떠서 모든 테스트가 같이 쓴다.

### 테스트 하네스 (`src/test/java/com/mapmeet/api/support/`)

| 부모 클래스 | 용도 | 데이터 |
|---|---|---|
| `IntegrationTestSupport` | API·서비스 테스트 (전체 앱 + MockMvc) | 실제로 커밋, 테스트 뒤 `DatabaseCleaner`가 비움 (카테고리 시드는 유지) |
| `RepositoryTestSupport` | 엔티티·리포지토리·Querydsl 테스트 | 테스트마다 롤백 |

- `fixtures`: 제약을 통과하는 기본값으로 데이터를 만든다. `member()`, `admin()`, `place()`, `meeting(host)`, `requested(meeting, member)`, `approved(meeting, member)`, `find(type, id)`. 바꿀 값만 지정한다: `fixtures.meeting(host, m -> m.capacity(2))`
- `auth`: `mockMvc.perform(get("/api/...").with(auth.as(member)))`
- `clock`: 규칙에 쓰는 시각은 `Clock` 빈에서 가져오고, 테스트에서는 `TestClock`(기본 2027-01-04 10:00 KST)으로 바뀐다. `clock.set(...)`, `clock.advance(Duration.ofMinutes(31))`로 마감·만료를 검증한다.

## 개발 방식: TDD

모든 기능은 Red → Green → Refactor로 만든다. 실패하는 테스트를 먼저 쓰고 실패를 확인한 뒤, 통과시키는 가장 작은 코드를 쓰고, 통과한 상태에서만 정리한다. 핵심 규칙은 `CLAUDE.md`, 영역별 코드 규칙은 `.claude/rules/`, 절차는 `.claude/skills/tdd/SKILL.md`에 있다.

Claude Code에서는 테스트 변경 없이 운영 코드를 고치려 하면 훅이 사용자 승인을 요청하고, 셸로 운영 코드를 쓰는 것은 막는다.

Claude Code가 작업을 끝내려 하면 테스트 게이트(Stop 훅)가 `build`를 돌린다. 실패하면 종료를 막고 실패 목록을 돌려줘 전체가 통과할 때까지 고치게 한다. 코드 변경이 없으면 건너뛴다. 수정 루프는 코드 오류(테스트·컴파일·포맷)에만 최대 3번 돌고, 그 뒤에도 실패하면 멈추고 사용자에게 알린다. 환경 문제(Docker, 네트워크, 디스크, 파일 잠금, JDK)나 원인 불명 실패는 루프 없이 바로 알린다.

## 브랜치 전략: Git Flow

`main`(배포 버전, `vX.Y.Z` 태그) · `develop`(통합) · `feature/*` · `release/X.Y.Z` · `hotfix/X.Y.Z`를 쓴다. `main`과 `develop`에는 직접 커밋·push하지 않고, 모든 합치기는 GitHub PR의 병합 커밋으로 한다. 자세한 절차는 `.claude/skills/git-flow/SKILL.md`에 있다.

```powershell
git switch -c feature/<기능> develop
# 작업, 커밋
git push -u origin feature/<기능>
gh pr create --base develop
```

## 개발 자동화

| 장치 | 하는 일 |
|---|---|
| Spring Java Format | `.\gradlew.bat format`으로 정리, `build`가 포맷을 검사 |
| git 훅 (`.githooks/`) | pre-commit: 브랜치 규칙(main·develop 직접 커밋 금지, 이름 규칙), 포맷 검사, 커밋된 마이그레이션 수정·삭제 차단. pre-push: main·develop 직접 push 차단 |
| GitHub Actions (`.github/workflows/ci.yml`) | main·develop push와 모든 PR마다 `build` 실행, 실패하면 테스트 리포트 첨부 |
| Claude Code (`CLAUDE.md`, `.claude/`) | 핵심 작업 규칙(`CLAUDE.md`, 항상 불러옴), 경로별 코드 규칙(`.claude/rules/`, 해당 파일을 다룰 때만 불러옴), 커밋된 마이그레이션 수정·강제 push·볼륨 삭제를 막는 훅, TDD 훅, 테스트 게이트, `/tdd`·`/verify`·`/new-migration`·`/git-flow` 스킬, `rule-reviewer` 검토 에이전트 |

새로 클론했으면 훅을 한 번 켠다:

```powershell
git config core.hooksPath .githooks
```

## 스키마 관리

- 스키마는 Flyway만 바꾼다. JPA는 `ddl-auto: validate`로 엔티티와 테이블이 맞는지만 확인한다.
- `V1__init_schema.sql`은 설계 단계에서 검증한 스키마(테이블 14개, 트리거 1개, 프로시저 2개)다. 이미 적용된 마이그레이션 파일은 고치지 말고 `V2__...sql`처럼 새 파일을 추가한다.
- 트리거·프로시저를 만들려면 MySQL에 `log_bin_trust_function_creators=1`이 필요하다(`compose.yaml`과 테스트 컨테이너에 설정됨). 운영 DB에도 같은 설정이 필요하다.

설계 문서는 `docs/erd/`에 있다 (ERD, 규칙 대응표, 스키마 검증 스크립트).

## 패키지 구조

도메인으로 먼저 나누고, 도메인 안은 역할별 하위 패키지로 나눈다. 필요한 계층만 만든다.

```
com.mapmeet.api
├── global
│   ├── config      Querydsl, Security, Clock 설정
│   ├── security    JWT 발급·검증, 인증 필터, 401·403 응답 연결
│   ├── error       공통 오류 응답 (ErrorCode, ApiException, GlobalExceptionHandler)
│   ├── response    공통 성공 응답 (ApiResponse)
│   ├── paging      페이징 상수·offset 계산, PagedResult, PageInfo
│   └── common      생성·수정 시각 공통 컬럼
└── domain
    ├── member      회원가입, 회원, 리프레시 토큰, 재가입 제한, 탈퇴 회원 보관
    │   ├── api           SignupController
    │   ├── application   SignupService, SignupCommand
    │   ├── domain        Member, RefreshToken, RejoinRestriction, enum
    │   └── repository    MemberRepository, RejoinRestrictionRepository
    ├── identity    본인인증
    │   ├── api           mock 본인인증 API
    │   ├── application   IdentityVerificationClient·MockIdentityIssuer(인터페이스), mock 인증 서비스, CiHasher
    │   └── infra         mock 구현체 (실제 업체 연동 시 여기만 바꾼다)
    ├── category    카테고리 (api, application, domain, repository)
    ├── place       장소 (공공데이터)
    ├── meeting     모임, 참가, 방장 취소 요청·투표
    ├── chat        채팅 메시지
    ├── sanction    위반 원장, 제재
    └── report      신고·이의 제기
```

| 하위 패키지 | 담는 것 |
|---|---|
| `api` | 컨트롤러, 요청·응답 record |
| `application` | 서비스(유스케이스), 커맨드, 외부 연동 인터페이스 |
| `domain` | 엔티티, enum, 값 객체, 컨버터 |
| `repository` | Spring Data·Querydsl 리포지토리 |
| `infra` | 외부 연동 구현체 |

레이어는 건너뛰지 않는다: Controller(`api`) → Service(`application`) → Repository(`repository`). 컨트롤러는 리포지토리와 `infra` 구현체를 직접 쓰지 않고, 서비스는 `api`와 `infra`를 모른다(외부 연동은 `application`의 인터페이스를 `infra`가 구현). `domain`은 다른 계층을 알지 못한다. 이 규칙은 `LayerDependencyTest`(ArchUnit)가 빌드 때마다 검사한다.

### 엔티티 매핑 원칙

- 테이블 14개에 엔티티 14개. 컬럼 정의(enum, set, char, unsigned)는 `columnDefinition`으로 스키마와 똑같이 맞춰 `validate`를 통과시킨다.
- 연관관계는 모두 `@ManyToOne(LAZY)` 단방향이다. 컬렉션 매핑은 필요해질 때 추가한다.
- 엔티티에 setter를 두지 않는다. 생성은 빌더나 정적 팩터리로 하고, 상태 변경 메서드는 API를 만들 때 규칙과 함께 추가한다.
- 생성 컬럼(`host_meeting_id`, `active_meeting_id`, `pending_meeting_id`, `appeal_participation_id`, `cancel_appeal_key`)은 DB 전용이라 매핑하지 않는다.
- `place.location`은 JTS `Point`(SRID 4326)이다. JTS는 x = 경도, y = 위도이고, 축 변환은 Hibernate Spatial이 처리한다(테스트로 확인).
- `meeting.age_bands`(MySQL SET)는 `Set<AgeBand>`로 변환하고, 비어 있으면 NULL(연령 무관)로 저장한다.
- `withdrawn_member_archive`, `rejoin_restriction`은 탈퇴 프로시저가 쓰고 애플리케이션은 읽기만 한다.
- 승인 인원(`approved_count`)은 정원 초과를 막기 위해 조건부 UPDATE 쿼리로만 올린다.

## 아직 없는 것

- 카테고리 외 리포지토리와 서비스, 엔티티 상태 변경 메서드
- 로그인·토큰 재발급 API (`refresh_token` 테이블 사용)
- 실제 본인인증 업체 연동 (지금은 mock)
