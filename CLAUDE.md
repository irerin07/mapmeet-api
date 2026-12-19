# mapmeet-api

지도 기반 모임 앱의 백엔드. Java 21, Spring Boot 4.2, MySQL 8.4, JPA(Hibernate 7), Querydsl 7.8(OpenFeign 포크), Flyway, JWT.
사용자와는 한국어로 대화한다. 기술 용어는 쉬운 말로 풀어 쓴다.

## 명령

- 빌드 + 포맷 검사 + 전체 테스트: `./gradlew build` (Docker Desktop이 켜져 있어야 한다. Testcontainers가 MySQL을 띄운다)
- 테스트만: `./gradlew test`, 한 클래스만: `./gradlew test --tests '*EntityMappingTest'`
- 코드 포맷 적용: `./gradlew format` (Spring Java Format, 탭 들여쓰기). 검사는 `build`에 포함된다
- 로컬 실행: `docker compose up -d` 후 `./gradlew bootRun` (8080이 막혀 있으면 `--args='--server.port=8090'`)
- 작업을 마쳤다고 말하기 전에 `/verify` 스킬로 빌드 전체를 돌리고 결과를 보고한다

## 기준 문서

- 기획 규칙과 스키마 대응표: `docs/erd/ERD.md`의 "기획 규칙이 스키마에 들어간 곳". 규칙을 구현할 때 먼저 읽는다
- 스키마 원본: `src/main/resources/db/migration/`. `docs/erd/schema.sql`은 V1 시점 사본이다
- 기획서 원문은 저장소 밖(Claude Docs)에 있다. 규칙이 애매하면 추측하지 말고 사용자에게 묻는다

## 개발 방식: TDD (모든 기능에 엄격히 적용)

기능 추가, 버그 수정, 규칙 변경은 예외 없이 Red → Green → Refactor 순서로 한다. 절차는 `/tdd` 스킬을 따른다.

1. **Red**: 운영 코드보다 테스트를 먼저 쓴다. 테스트를 돌려 **실패하는 것을 눈으로 확인**한다.
   실패 이유가 "기능이 없어서"여야 한다. 픽스처 실수나 오타로 실패한 것은 Red가 아니다.
   새 클래스·메서드라서 컴파일이 안 되면, 시그니처만 있는 빈 껍데기(`throw new UnsupportedOperationException()` 또는 빈 값 반환)를 만들어 컴파일만 통과시키고, 검증(assertion) 실패를 확인한다.
2. **Green**: 그 테스트를 통과시키는 **가장 작은** 운영 코드만 쓴다. 테스트가 요구하지 않는 기능을 미리 넣지 않는다.
3. **Refactor**: 테스트가 모두 통과한 상태에서만 구조를 정리한다. 정리 중에는 동작을 바꾸지 않는다.
4. 사이클 하나는 규칙 하나(또는 경우 하나)다. 다음 경우는 새 Red부터 다시 시작한다.

- 버그 수정도 버그를 재현하는 실패 테스트부터 쓴다.
- 기획 규칙은 허용되는 경우와 막히는 경우를 각각 별도 사이클로 만든다. 경계값(정확히 3회, 마감 1분 전·후)을 테스트한다.
- 테스트를 통과시키려고 테스트를 고치거나 지우지 않는다. 테스트가 틀렸다고 판단되면 사용자에게 먼저 말한다.
- 운영 코드(`src/main/java`)는 Edit/Write 도구로만 고친다. 셸(heredoc, sed)로 운영 코드를 쓰지 않는다 (TDD 훅을 우회하게 된다).
- 작업 테스트 파일에 변경이 없는데 운영 코드를 고치려 하면 훅이 사용자 승인을 요청한다. 순수 리팩터링이면 그 이유를 설명하고 승인을 받는다.
- 보고할 때 Red 단계의 실패 메시지와 Green 단계의 통과 결과를 함께 보여 준다.

### 테스트 게이트 (Stop 훅)

- 턴을 끝내려 할 때 `.claude/hooks/test_gate.py`가 `./gradlew build`를 돌린다. 하나라도 실패하면 종료가 막히고 실패 목록이 돌아온다. 전체가 통과할 때까지 고친다.
- 코드(src, Gradle 설정)에 커밋되지 않은 변경이 없거나 마지막 통과 이후 바뀐 게 없으면 빌드를 건너뛴다.
- 턴은 Green 상태로 끝낸다. Red 단계(실패 확인)는 턴 중간에만 있다.
- 게이트를 통과하려고 테스트를 고치거나 지우거나 `@Disabled`를 붙이지 않는다.
- 테스트가 틀렸거나 사용자 결정이 필요하면, 코드를 더 바꾸지 말고 이유와 남은 실패를 설명하고 끝낸다. 코드 변경 없는 재종료는 게이트가 허용하고 사용자에게 경고를 띄운다.
- 수정 루프는 **코드 오류**(실패한 테스트, 컴파일 오류, 포맷 오류, 잘못된 의존성 좌표)에만 돈다.
  환경 문제(Docker·Testcontainers, 네트워크, 디스크, 파일 잠금·권한, JDK·Gradle 데몬)나 원인을 특정할 수 없는 실패(빌드 스크립트 오류 등)는 게이트가 루프 없이 바로 사용자에게 알린다. 이런 실패를 코드를 바꿔서 피해 가려고 하지 않는다.
- 수정 시도는 최대 3번이다. 세 번째 수정 뒤에도 실패하면 게이트가 루프를 멈추고 사용자에게 알린다. 그때는 남은 실패와 시도한 내용을 숨기지 말고 보고한다.

## 스키마 규칙

- 스키마는 Flyway로만 바꾼다. JPA는 `ddl-auto: validate`라서 엔티티가 테이블과 다르면 앱이 뜨지 않는다
- 커밋된 마이그레이션 파일은 절대 고치지 않는다 (훅이 막는다). 새 `V{n}__설명.sql`을 추가한다: `/new-migration` 스킬
- DB 제약(CHECK, UNIQUE, 트리거, 프로시저)이 규칙의 마지막 방어선이다. 애플리케이션 검사가 있어도 DB 제약을 지우지 않는다
- 트리거·프로시저가 막는 오류는 SIGNAL 메시지(`REAPPLY_REJECTED`, `REAPPLY_CANCEL_LIMIT`, `WITHDRAW_ACTIVE_MEETING`)로 구분한다

## 코드 규칙

- 패키지: 도메인으로 먼저 나누고, 도메인 안은 역할별 하위 패키지로 나눈다 (`domain/<도메인>/<계층>`). 필요한 계층만 만든다
  - `api`: 컨트롤러, 요청·응답 record
  - `application`: 서비스(유스케이스), 커맨드, 외부 연동 인터페이스
  - `domain`: 엔티티, enum, 값 객체, 컨버터
  - `repository`: Spring Data·Querydsl 리포지토리
  - `infra`: 외부 연동 구현체 (예: 본인인증 mock)
  - 도메인을 가리지 않는 것은 `global/` 아래에 둔다: `config`, `security`, `error`, `response`(성공 응답 틀 `ApiResponse`), `paging`, `common`(공통 엔티티 컬럼)
- 레이어를 절대 건너뛰지 않는다: Controller(`api`) → Service(`application`) → Repository(`repository`)
  - 컨트롤러는 리포지토리와 `infra` 구현체를 직접 쓰지 않는다. 조회 한 줄이라도 서비스를 거친다
  - 트랜잭션(`@Transactional`)은 서비스에 건다. 컨트롤러에 걸지 않는다
  - 서비스는 `api`와 `infra`를 모른다. 외부 연동은 `application`에 인터페이스를 두고 `infra`가 구현한다 (예: `IdentityVerificationClient`, `MockIdentityIssuer`)
  - 리포지토리는 `domain`만, `domain`은 다른 계층을 알지 못한다. `global`은 `domain`을 모른다
  - 컨트롤러가 서비스가 돌려준 엔티티를 응답 DTO로 바꾸는 것은 된다 (`CategoryResponse.from(category)`)
  - `LayerDependencyTest`(ArchUnit)가 이 규칙을 검사한다. 테스트가 깨지면 규칙을 고치지 말고 코드를 고친다
- 테스트는 대상 클래스와 같은 패키지에 둔다 (API 테스트는 `domain/<도메인>/api`)
- 엔티티: setter 금지. 생성은 빌더나 정적 팩터리, 상태 변경은 규칙 이름을 딴 메서드(`approve()`, `cancel(now)`)로 한다
- 연관관계는 `@ManyToOne(fetch = LAZY)` 단방향이 기본이다. 컬렉션 매핑은 꼭 필요할 때만 추가한다
- enum 컬럼은 `@Enumerated(STRING)` + 스키마와 같은 `columnDefinition`
- 시간: 규칙에 쓰는 "지금"은 반드시 주입받은 `Clock`에서 가져온다 (`LocalDateTime.now(clock)`). `LocalDateTime.now()` 직접 호출 금지. 시간대는 Asia/Seoul
- 승인 인원(`approved_count`)처럼 동시성이 걸린 값은 조건부 UPDATE로 바꾼다 (읽고 더해서 저장하지 않는다)
- 조회 API에서 엔티티를 그대로 반환하지 않는다. 응답은 record DTO로 만든다
- 페이징: Spring Data의 `Pageable`(·`PageRequest`·`Page`·`Slice`)을 쓰지 않는다. 컨트롤러는 `page`와 `size`를 각각 `int`로 받고, 서비스·리포지토리에도 int 그대로 넘긴다
  - `page`는 1부터, `size`는 기본 20·최대 100. 범위를 벗어나면 400 `VALIDATION_FAILED`, 숫자가 아니면 400 `INVALID_REQUEST`
  - 상수·메시지·`offset(page, size)`은 `global.paging.Paging`에 있다. 파라미터 선언은 `Paging`의 Javadoc 예시를 그대로 쓴다
  - 기본은 count 쿼리 없이 다음 페이지 여부만 안다: 쿼리는 `.offset(Paging.offset(page, size)).limit(Paging.fetchSize(size))`(size + 1개)로 자르고, 서비스는 `PagedResult.fromFetched(rows, page, size)`를 돌려준다
  - 전체 개수가 꼭 필요한 화면(페이지 번호 버튼, 관리자 목록)만 `.limit(size)` + count 쿼리 후 `PagedResult.withTotal(rows, page, size, total)`. 무한 스크롤·지도 목록에는 count를 붙이지 않는다
  - 컨트롤러는 `ApiResponse.paged(result.map(XResponse::from))`로 응답한다
  - `PagingRuleTest`(ArchUnit)가 Spring Data 페이징 타입 사용을 막는다
- 요청·응답 DTO는 컨트롤러 안에 중첩하지 않고 `api` 패키지에 파일 하나씩 둔다 (`SignupRequest`, `SignupResponse`). 요청을 커맨드·도메인 값으로 바꾸는 메서드(`toCommand()`)는 DTO에 package-private으로 둔다. 다른 타입 안에 record·클래스를 중첩하지 않는다
- 개인정보(실명, 생년월일, 이메일, CI)는 로그에 남기지 않는다
- 닉네임 금칙어는 두지 않는다. 운영자 사칭은 UI 표시로 막는다: 다른 회원에게 보이는 회원 정보 응답(프로필, 참가자 목록, 채팅 작성자 등)에는 `role`에서 나온 운영자 표시를 함께 내려 화면이 닉네임 옆에 배지를 단다
- 요청 문자열은 DB 컬럼 길이를 넘지 않게 요청 record에서 `@Size`로 막는다. 넘으면 저장 단계에서 500이 된다
- 응답 형식: 성공은 `{"data": ...}`(단건은 객체, 목록은 배열), 오류는 `{"error": {...}}`다. 성공·실패는 HTTP 상태 코드로 정한다. 오류를 200으로 내보내지 않는다
  - 컨트롤러는 `ApiResponse.of(dto)` / `ApiResponse.of(list)` / `ApiResponse.paged(result)`로 감싸서 돌려준다. 헤더·상태가 필요하면 `ResponseEntity<ApiResponse<…>>`, 본문이 없으면 `void`나 `ResponseEntity<Void>`. DTO를 그대로 반환하지 않는다 (`ResponseEnvelopeRuleTest`가 막는다)
  - 페이징 목록은 `page`(`PageInfo`: number(1부터)·size·hasNext, count한 목록만 totalElements)가 `data` 옆에 붙는다. 다른 값에서 계산되는 필드(totalPages, hasPrevious 등)는 넣지 않는다
  - 요청한 검색 조건을 응답에 되돌려주지 않는다. 서버가 조건을 바꾸는(기본값 채움, 보정) API가 실제로 생기면 그때 정한다
- 오류: 규칙 위반은 `ApiException(ErrorCode.X)`로 던진다. 응답은 `GlobalExceptionHandler`가 `{"error": {code, message[, fieldErrors]}}`로 만든다. Spring Security의 401·403도 `SecurityErrorHandler`가 같은 핸들러로 넘긴다. 새 오류는 `ErrorCode`에 상태와 사용자용 문장을 함께 추가한다
- 입력 형식(길이, 패턴)은 요청 record의 Bean Validation으로, DB 상태가 필요한 규칙은 서비스에서 검사한다. 유니크 중복은 미리 조회하지 말고 제약 위반을 잡아 `ErrorCode`로 바꾼다
- CI 원문은 저장하지 않는다. `CiHasher`(HMAC-SHA256) 결과만 저장·비교한다
- 줄바꿈과 들여쓰기는 Spring Java Format(`format`)에 맡긴다. 손으로 정렬하지 않는다 (record 컴포넌트 정렬 등은 `checkFormat`에서 걸린다)
- 메서드 안에서는 논리 단계마다 빈 줄로 나눈다 (포맷터는 빈 줄을 건드리지 않으므로 직접 지킨다)
  - 가드 블록(`if (...) { throw/return }`)이 끝나면 다음 문장 전에 빈 줄
  - 연달아 오는 `if` 블록 사이에 빈 줄
  - 앞에 다른 작업이 있으면 마지막 `return` 앞에 빈 줄. 블록 안에 `return` 한 줄뿐이면 넣지 않는다
  - 객체를 만드는 부분과 저장·사용하는 부분 사이에 빈 줄 (`Member.builder()...build();` → 빈 줄 → `save`)
  - 값을 구하고 바로 그 값을 검사 하나로 확인하면 한 단계로 보고 붙인다 (`String ciHash = ...;` 바로 다음 `if`). 뒤에 `if`가 여러 개 이어지거나 여러 단계에서 쓰는 값이면 선언 뒤에 빈 줄을 둔다
  - 예시: `SignupService.signup()`, `SignupService.duplicateError()`

## 테스트 규칙

- 테스트는 H2나 목 DB가 아니라 Testcontainers의 실제 MySQL로 돈다. 테스트 하네스는 `src/test/java/com/mapmeet/api/support/`에 있다
- API·서비스 테스트: `IntegrationTestSupport`를 상속한다. 트랜잭션 없이 커밋되고, 테스트 뒤 `DatabaseCleaner`가 비운다
- 엔티티·리포지토리·Querydsl 테스트: `RepositoryTestSupport`를 상속한다. 테스트마다 롤백된다
- 데이터는 `fixtures`(TestFixtures)로 만든다: `member()`, `admin()`, `place()`, `meeting(host)`, `requested(...)`, `approved(...)`, `find(...)`
- 인증 요청은 `.with(auth.as(member))`, 시간 규칙은 `clock.set(...)`, `clock.advance(...)`로 검증한다. 기본 시각은 2027-01-04 10:00
- 테스트가 운영 코드보다 먼저다 (위 TDD 절차). 테스트 이름은 한국어로 규칙을 설명한다
- 새 컨텍스트를 만드는 설정(@MockitoBean, @TestPropertySource)은 테스트를 느리게 하니 꼭 필요할 때만 쓴다

## Git: 기본 Git Flow

| 브랜치 | 역할 | 만드는 곳 → 합치는 곳 |
|---|---|---|
| `main` | 배포된 버전만. 합칠 때마다 버전 태그 `vX.Y.Z` | 직접 커밋·push 금지 |
| `develop` | 다음 배포를 모으는 통합 브랜치 | 직접 커밋·push 금지 |
| `feature/<기능>` | 기능 하나 | `develop` → `develop` |
| `release/<X.Y.Z>` | 배포 준비 (버전, 문서, 막판 버그만. 새 기능 금지) | `develop` → `main`, 그리고 `develop` |
| `hotfix/<X.Y.Z>` | 운영 긴급 수정 | `main` → `main`, 그리고 `develop` |

- 작업을 시작하면 먼저 알맞은 브랜치를 만든다: `git switch -c feature/<기능> develop`. `main`·`develop`에서 바로 작업하지 않는다
- 브랜치 이름은 영어 소문자·숫자·하이픈: `feature/meeting-cancel-vote`, `release/0.1.0`, `hotfix/0.1.1`
- 합치기는 **항상 GitHub PR**로 하고, 방식은 **병합 커밋**(Create a merge commit)이다. 로컬에서 `main`·`develop`으로 merge하지 않는다
  - PR 만들기: `gh pr create --base develop --head feature/<기능>` (release·hotfix는 `--base main`으로 만든 뒤, 합쳐지면 `develop`으로 PR을 하나 더 만든다)
  - CI(빌드 · 포맷 검사 · 테스트)가 통과한 PR만 합친다. 무료 비공개 저장소라 GitHub 브랜치 보호를 쓸 수 없어 강제되지 않으므로, 합치기 전에 `gh pr checks <번호> --watch`로 직접 확인한다
  - 저장소 설정에서 PR 병합 방식은 병합 커밋만 켜져 있다 (스쿼시·리베이스 꺼짐)
- 버전은 SemVer, 프로토타입은 `0.x`. `main`에 release·hotfix가 합쳐지면 그 병합 커밋에 `vX.Y.Z` 태그를 붙여 push한다
- 합친 뒤에는 로컬을 맞춘다: `git switch develop && git pull --ff-only`
- 커밋, push, PR 생성, PR 병합은 사용자가 요청할 때만 한다
- 커밋 메시지는 한국어로, 첫 줄에 무엇을 했는지 쓰고 본문에 항목을 정리한다
- git 훅(`.githooks/`)이 브랜치 규칙, 포맷, 마이그레이션 수정을 검사한다. 새로 클론했으면 `git config core.hooksPath .githooks`
- `--no-verify`, 강제 push, 볼륨 삭제는 하지 않는다 (훅이 막는다)
