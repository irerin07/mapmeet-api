# mapmeet-api

지도 기반 모임 앱 백엔드 (프로토타입).

## AI 활용 방식

이 프로젝트는 혼자 기획하고, 코드는 AI 코딩 도구 [Claude Code](https://claude.com/claude-code)와 함께 쓴다. 원칙은 하나다: **AI에게 규칙을 말로 부탁하지 않고, 문서로 알려 주고 자동 장치로 지키게 한다.** AI는 긴 작업 중에 규칙을 잊거나 "테스트는 나중에" 같은 지름길을 고를 수 있으므로, 그 지름길을 도구 수준에서 막고, 사람이 판단할 일은 반드시 사람에게 돌아오게 만들었다.

### 역할 분담

| 내가 하는 일 | AI가 하는 일 |
|---|---|
| 기획 규칙 결정 (참가·취소·노쇼·제재 등), 애매한 규칙 판단 | 규칙을 테스트로 옮기고, 테스트를 통과하는 코드 작성 |
| 설계 방향과 코드 규칙 정하기 (`CLAUDE.md`, `.claude/rules/`) | 규칙에 맞춰 구현하고, 기획서·API 문서·ERD를 코드와 맞춤 |
| push, PR 생성, 병합 승인 | TDD 사이클마다 커밋, CI 실패 원인 분석과 수정안 제시 |

### 1. 규칙은 문서로, 필요한 만큼만 읽힌다

- `CLAUDE.md`: 매번 읽히는 핵심 규칙 (명령어, 패키지 구조, TDD, Git 절차, 멈추고 물어야 하는 경우)
- `.claude/rules/`: 영역별 코드 규칙(API, 영속성, 스키마, 테스트, 코드 스타일). 해당 경로의 파일을 다룰 때만 읽혀, AI가 한 번에 읽는 분량(컨텍스트)을 아낀다
- 기획서가 사용자 규칙의 기준이고, 규칙이 애매하면 AI가 추측하지 않고 묻는다. 작업 중 정한 규칙은 기획서와 업데이트 로그에 버전으로 남긴다
- 기능 하나 = 대화 세션 하나. 다음 작업에 이어 갈 맥락은 대화가 아니라 문서·PR 설명에 남겨, 긴 대화에서 생기는 기억 손실을 피한다

### 2. TDD를 훅으로 강제한다

훅은 AI가 도구를 쓰거나 작업을 끝내려 할 때 자동으로 끼어드는 검사 스크립트다 (`.claude/hooks/`).

| 장치 | 막는 지름길 |
|---|---|
| `guard_tdd.py` | 테스트를 바꾸지 않고 운영 코드부터 고치기 → 사람의 승인 필요 |
| `guard_bash.py` | 위 검사를 셸 명령으로 우회해 운영 코드 쓰기 → 차단 |
| `guard_cycle_commit.py` | 끝난 사이클을 커밋하지 않고 다음 사이클 시작 → 차단. 사이클은 기능 체크리스트로 추적한다 |
| `test_gate.py` (Stop 훅) | 빌드가 깨진 채 "끝났다"고 보고하기 → 전체 빌드(포맷 검사 + 실제 MySQL 테스트)가 통과할 때까지 종료 불가. 코드 오류만 최대 3번 고치고, 환경 문제(Docker, 네트워크 등)는 코드로 피해 가지 않고 바로 알린다 |
| `feature_loop.py` | 기능이 덜 끝났는데 멈추기 → 체크리스트에 남은 항목으로 돌려보낸다. 애매한 규칙·예상 못 한 상황이면 사유를 남기고 멈춰 사람에게 묻는다 |

그래서 기능 하나는 "실패하는 테스트 확인(Red) → 통과(Green) → 정리 → 커밋"을 사이클마다 반복하며 진행되고, 사람은 사이클마다 지시하지 않아도 된다.

### 3. 되돌리기 어려운 일은 사람이 한다

- 강제 push, git 훅 우회(`--no-verify`), DB 볼륨 삭제, Flyway clean은 AI가 실행할 수 없다 (`guard_bash.py`)
- 이미 커밋된 DB 마이그레이션은 고칠 수 없다 (`guard_migration.py`)
- `main`·`develop`에 직접 커밋·push할 수 없고, 브랜치 이름도 Git Flow 규칙을 따라야 한다 (`guard_gitflow.py`)
- 모든 push 앞에 승인 창이 뜨고, 올라갈 커밋과 바뀐 파일을 보여 준다 (`confirm_push.py`)
- PR의 CI가 실패하면 AI가 깨어나 원인을 고치지만, push 전에 실패 로그·수정 이유·diff·로컬 빌드 결과를 보여 주고 승인을 받는다

### 4. 구조 규칙은 테스트가 검사한다

AI가 규칙을 잊어도 빌드가 실패하도록, 지켜야 할 구조를 테스트로 만들었다.

- `LayerDependencyTest`: 계층 건너뛰기(컨트롤러 → 리포지토리 직접 호출 등) 금지
- `PagingRuleTest`, `ResponseEnvelopeRuleTest`: 페이징 방식과 응답 형식 통일
- `ApiDocsCoverageTest`: 코드의 API 목록과 프런트엔드용 API 문서(`docs/api.md`)가 어긋나면 실패

### 5. 검토와 위임

- `rule-reviewer` 에이전트: 커밋 전에 읽기 전용으로 기획 수치(취소 횟수, 마감 시각 등), 시간 처리, 동시성, 테스트 누락을 검토하고 문제 목록만 돌려준다
- 보조 AI(서브에이전트)에는 문서 조회·넓은 검색처럼 결과만 필요한 일만 맡기고, 구현·설계 판단·규칙 검토는 메인 AI가 직접 한다

### 결과 (2026년 12월 기준)

PR 32개 병합, 테스트 메서드 290여 개. 모든 PR마다 GitHub Actions가 실제 MySQL 컨테이너로 전체 테스트를 돌린다.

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

프런트엔드용 API 문서는 [docs/api.md](docs/api.md)에 있다 (요청·응답 형식, 오류 코드, 토큰 사용법, API별 요청·응답·오류). API를 바꾸는 PR은 이 문서도 함께 고친다.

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

Claude Code에서 이 절차를 강제하는 훅(테스트 우선 확인, 사이클별 커밋, 테스트 게이트)은 맨 위 [AI 활용 방식](#ai-활용-방식)에 정리했다.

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
| git 훅 (`.githooks/`) | pre-commit: 브랜치 규칙(main·develop 직접 커밋 금지, 이름 규칙), 포맷 검사, 커밋된 마이그레이션 수정·삭제 차단. commit-msg: 제목 다음 줄이 빈 줄인지 검사. pre-push: main·develop 직접 push 차단 |
| GitHub Actions (`.github/workflows/ci.yml`) | main·develop push와 모든 PR마다 `build` 실행, 실패하면 테스트 리포트 첨부 |
| Claude Code (`CLAUDE.md`, `.claude/`) | 핵심 작업 규칙(`CLAUDE.md`, 항상 불러옴), 경로별 코드 규칙(`.claude/rules/`, 해당 파일을 다룰 때만 불러옴), 커밋된 마이그레이션 수정·강제 push·볼륨 삭제를 막는 훅, TDD 훅, 테스트 게이트, `/tdd`·`/verify`·`/new-migration`·`/git-flow` 스킬, `rule-reviewer` 검토 에이전트 |

새로 클론했으면 훅을 한 번 켠다:

```powershell
git config core.hooksPath .githooks
```

켜지 않은 채 Claude Code 세션을 시작하면 SessionStart 훅(`.claude/hooks/check_githooks.py`)이 알려 준다.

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
│   ├── config      Querydsl, Security, Clock, 주기 작업(스케줄·잠금) 설정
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
| `scheduler` | 주기 작업(`@Scheduled`). 컨트롤러처럼 서비스만 부른다 |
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
- 승인 인원(`approved_count`)은 정원 초과를 막기 위해 조건부 UPDATE 쿼리로만 올리고 내린다.
- 같은 회원의 요청을 한 줄로 세울 때는 회원 행을 잠근다(`MemberRepository.findByIdForUpdate`, 트랜잭션의 첫 조회). MySQL은 쿼리별 잠금 대기 시간을 지원하지 않아, 그 조회 동안만 연결의 `innodb_lock_wait_timeout`을 3초로 줄였다가 되돌린다. 넘으면 서비스가 409 `REQUEST_IN_PROGRESS`로 바꾼다. 모임 행 잠금(`MeetingLock`)도 같은 방식이고, 둘 다 잠글 때는 모임 → 회원 순이다. 상태 하나만 바꾸는 요청은 잠그지 않고 조건을 건 UPDATE로 끝낸다.
- 모임 개설은 `Idempotency-Key` 헤더(UUID)를 `meeting.create_request_key`에 저장해, 같은 키로 다시 온 요청에 처음 만든 모임을 돌려준다. 처음 요청의 내용 해시도 `create_request_hash`에 저장해, 같은 키로 내용을 바꿔 보내면 422 `IDEMPOTENCY_KEY_REUSED`로 답한다.

## 아직 없는 것

- 남은 모임 기능(참가자가 있는 모임의 취소, 체크인, 노쇼 판정)과 그에 필요한 엔티티 상태 변경 메서드
- 실제 본인인증 업체 연동 (지금은 mock)
