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

## 스키마 규칙

- 스키마는 Flyway로만 바꾼다. JPA는 `ddl-auto: validate`라서 엔티티가 테이블과 다르면 앱이 뜨지 않는다
- 커밋된 마이그레이션 파일은 절대 고치지 않는다 (훅이 막는다). 새 `V{n}__설명.sql`을 추가한다: `/new-migration` 스킬
- DB 제약(CHECK, UNIQUE, 트리거, 프로시저)이 규칙의 마지막 방어선이다. 애플리케이션 검사가 있어도 DB 제약을 지우지 않는다
- 트리거·프로시저가 막는 오류는 SIGNAL 메시지(`REAPPLY_REJECTED`, `REAPPLY_CANCEL_LIMIT`, `WITHDRAW_ACTIVE_MEETING`)로 구분한다

## 코드 규칙

- 패키지: `domain/<도메인>` 아래에 엔티티·enum·리포지토리·서비스·API를 함께 둔다. 설정은 `config`, 인증은 `security`
- 엔티티: setter 금지. 생성은 빌더나 정적 팩터리, 상태 변경은 규칙 이름을 딴 메서드(`approve()`, `cancel(now)`)로 한다
- 연관관계는 `@ManyToOne(fetch = LAZY)` 단방향이 기본이다. 컬렉션 매핑은 꼭 필요할 때만 추가한다
- enum 컬럼은 `@Enumerated(STRING)` + 스키마와 같은 `columnDefinition`
- 시간: 규칙에 쓰는 "지금"은 반드시 주입받은 `Clock`에서 가져온다 (`LocalDateTime.now(clock)`). `LocalDateTime.now()` 직접 호출 금지. 시간대는 Asia/Seoul
- 승인 인원(`approved_count`)처럼 동시성이 걸린 값은 조건부 UPDATE로 바꾼다 (읽고 더해서 저장하지 않는다)
- 조회 API에서 엔티티를 그대로 반환하지 않는다. 응답은 record DTO로 만든다
- 개인정보(실명, 생년월일, 이메일, CI)는 로그에 남기지 않는다

## 테스트 규칙

- 테스트는 H2나 목 DB가 아니라 Testcontainers의 실제 MySQL로 돈다. 테스트 하네스는 `src/test/java/com/mapmeet/api/support/`에 있다
- API·서비스 테스트: `IntegrationTestSupport`를 상속한다. 트랜잭션 없이 커밋되고, 테스트 뒤 `DatabaseCleaner`가 비운다
- 엔티티·리포지토리·Querydsl 테스트: `RepositoryTestSupport`를 상속한다. 테스트마다 롤백된다
- 데이터는 `fixtures`(TestFixtures)로 만든다: `member()`, `admin()`, `place()`, `meeting(host)`, `requested(...)`, `approved(...)`, `find(...)`
- 인증 요청은 `.with(auth.as(member))`, 시간 규칙은 `clock.set(...)`, `clock.advance(...)`로 검증한다. 기본 시각은 2027-01-04 10:00
- 규칙 하나마다 허용되는 경우와 막히는 경우를 모두 테스트한다. 테스트 이름은 한국어로 규칙을 설명한다
- 새 컨텍스트를 만드는 설정(@MockitoBean, @TestPropertySource)은 테스트를 느리게 하니 꼭 필요할 때만 쓴다

## Git

- 작업 브랜치는 `main` 하나다. 커밋과 push는 사용자가 요청할 때만 한다
- 커밋 메시지는 한국어로, 첫 줄에 무엇을 했는지 쓰고 본문에 항목을 정리한다
- pre-commit 훅(`.githooks/pre-commit`)이 포맷과 마이그레이션 수정을 검사한다. 새로 클론했으면 `git config core.hooksPath .githooks`
- `--no-verify`, 강제 push, 볼륨 삭제는 하지 않는다 (훅이 막는다)
