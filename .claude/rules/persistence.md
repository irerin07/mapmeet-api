---
paths:
  - "src/main/java/com/mapmeet/api/domain/*/domain/**"
  - "src/main/java/com/mapmeet/api/domain/*/repository/**"
  - "src/main/java/com/mapmeet/api/domain/*/application/**"
  - "src/main/java/com/mapmeet/api/domain/*/scheduler/**"
---

# 엔티티·서비스·리포지토리 규칙

## 엔티티
- setter 금지. 생성은 빌더나 정적 팩터리, 상태 변경은 규칙 이름을 딴 메서드(`approve()`, `cancel(now)`)로 한다
- 연관관계는 `@ManyToOne(fetch = LAZY)` 단방향이 기본이다. 컬렉션 매핑은 꼭 필요할 때만 추가한다
- enum 컬럼은 `@Enumerated(STRING)` + 스키마와 같은 `columnDefinition` (`ddl-auto: validate`라서 다르면 앱이 뜨지 않는다)

## 서비스
- 트랜잭션(`@Transactional`)은 서비스에 건다
- 규칙에 쓰는 "지금"은 반드시 주입받은 `Clock`에서 가져온다 (`LocalDateTime.now(clock)`). `LocalDateTime.now()` 직접 호출 금지. 시간대는 Asia/Seoul
- 승인 인원(`approved_count`)처럼 동시성이 걸린 값은 조건부 UPDATE로 바꾼다 (읽고 더해서 저장하지 않는다)
- 서비스는 다른 도메인의 리포지토리를 직접 쓰지 않는다. 다른 도메인의 데이터는 그 도메인 `application`의 입구(`MemberLock`, `PlaceReader`, `CategoryReader`)로 얻는다. "쓸 수 있는 회원·장소" 같은 판단과 그 예외 변환은 그 도메인 안에 한 번만 둔다 (`LayerDependencyTest`가 막는다)
  - 입구는 `@Component`이고 `@Transactional`을 붙이지 않아 부르는 쪽 트랜잭션에 참여한다. 이름은 하는 일로 짓는다: 조회는 `<도메인>Reader.getActive(id)`, 잠금은 `MemberLock`
  - 입구가 없으면 그 도메인 `application`에 새로 만든다. 다른 도메인 서비스끼리 서로 부르지 않는다 (순환이 생긴다)
- 같은 도메인 안의 리포지토리는 엔티티가 달라도 서비스가 직접 쓴다 (`MeetingCreateService` → `MeetingRepository`·`ParticipationRepository`, `MemberRegisterService` → 회원 리포지토리 3개). 경계는 엔티티가 아니라 도메인(패키지)이다
  - 대신 판단은 서비스에 짜지 않는다. 상태·역할을 정하는 규칙은 엔티티 메서드·정적 팩터리에(`Participation.host(meeting)`, `Participation.request(meeting, member)`), 반복되는 조회 조건은 이름 붙인 리포지토리 메서드에 둔다. 서비스는 언제 만들고 저장할지만 안다
  - 서비스가 상태 enum 상수(`*Status`)를 직접 쓰는 것은 `StatusJudgmentRuleTest`가 막는다. 나머지(역할 비교 등)는 ArchUnit으로 막을 수 없어 리뷰로 지킨다. 서비스에 `if (status == ... && role == ...)` 같은 판단이 보이면 엔티티로 옮긴다
  - 입구 클래스는 미리 만들지 않는다. 같은 도메인의 서비스 두 곳 이상에서 같은 판단·조회 조건이 반복될 때 엔티티·리포지토리 메서드로 모은다
- 동시 요청은 아래 순서로 막는다. 앞의 것으로 되면 뒤의 것을 쓰지 않는다. 이유 없이 잠그면 느려질 뿐 아니라 교착이 생긴다
  1. DB 제약: 하나만 있어야 하는 것 (한 모임의 진행 중 신청, 한 방장의 같은 시각 모임)
  2. 조건을 건 UPDATE 한 번: 행 하나의 상태나 값만 바꿀 때 (거절, 종료, 비밀번호). 0건이면 그사이 바뀐 것이다. 잠그지 않고 읽은 엔티티를 고쳐 저장하지 않는다. 모든 컬럼을 저장해 다른 요청이 바꾼 값을 덮어쓴다
  3. 잠금: 여러 행을 세고 저장하거나, 다른 행의 값으로 판단하고 저장할 때까지 그 값이 그대로여야 할 때. 무엇을 막는지 주석에 적는다. 겹쳤을 때의 피해가 작고 스스로 바로잡히면 잠그지 않는 것도 사용자에게 묻는다 (24시간 3번 취소는 잠그지 않기로 했다)
  - 교착이 나면 잠금을 더하기 전에, 원인이 된 잠금을 없앨 수 있는지 먼저 본다
- 회원의 여러 행을 세고 저장하면(진행 중 모임 3개 제한, 멱등키 확인) `MemberLock.lockActive(memberId)`를, 모임을 고치거나 모임 값으로 참가를 판단하면 `MeetingLock.lock(meetingId)`을 **트랜잭션의 첫 DB 읽기**로 부른다. 앞에 일반 조회가 있으면 그 시점 스냅샷을 계속 보게 되어 잠금이 검사를 지켜 주지 못한다. 잠금은 3초까지만 기다리고, 넘으면 409 `REQUEST_IN_PROGRESS`, 탈퇴 회원은 401 `UNAUTHORIZED` (`MemberLock`·`MeetingLock`이 바꾼다)
- 읽은 행을 바꾸지 않고 그대로이기만 하면 되면 공유 잠금(`lockShared`, `lockActiveShared`, `lockLatestShared`)을 쓴다. 공유 잠금을 쥔 채 그 행을 바꾸면 안 된다. 둘이 함께 바꾸려 하면 교착이 난다
- 둘 다 잠그면 순서는 항상 모임 → 회원이다. MySQL도 외래 키가 있는 행을 넣거나 그 키가 든 인덱스 값을 바꾸면 부모 행(회원·모임)을 잠그므로, 그 잠금까지 넣어 순서를 따진다
- 잠금을 쥔 채 비밀번호 해시 계산이나 외부 호출을 하지 않는다. 먼저 계산하고, 저장할 때 값이 그대로인지 확인한다
- 권한은 무엇이든 저장하기 전에 확인한다. 본 작업 앞에 따로 커밋하는 준비 작업도 마찬가지다
- 유니크 중복은 미리 조회하지 말고 제약 위반을 잡아 `ErrorCode`로 바꾼다 (동시에 들어오면 조회는 둘 다 통과한다)
- 외부 연동은 `application`에 인터페이스를 두고 `infra`가 구현한다 (예: `IdentityVerificationClient`). 외부 호출은 트랜잭션 밖에서 끝낸다. 안에서 부르면 응답을 기다리는 동안 DB 연결을 쥔다
- CI 원문은 저장하지 않는다. `CiHasher`(HMAC-SHA256) 결과만 저장·비교한다

## 주기 작업
- `domain/<도메인>/scheduler`의 `@Component`에 `@Scheduled(zone = "Asia/Seoul")`와 `@SchedulerLock(name, lockAtMostFor, lockAtLeastFor)`을 함께 붙인다. 서버가 여러 대일 수 있다. 스케줄러는 언제 도는지만 알고, 할 일은 서비스에 둔다
- 잠금은 `lockAtMostFor`가 지나면 풀리므로, 서비스는 두 번 돌아도 결과가 같게 만든다
- 주기 작업은 한 건이 실패해도 나머지를 계속 처리한다. 잠금 대기처럼 다시 하면 풀리는 실패만 `warn`으로 남기고 다음 실행으로 미룬다. 그 밖의 실패는 `error`로 남긴다
- 다시 해도 풀리지 않는 실패 한 건 때문에 사용자 요청이 계속 막히지 않게 한다 (예: 탈퇴한 신청자 때문에 방장이 모임을 취소하지 못함)
- 잡은 예외는 메시지만 남기지 말고 예외 객체와 대상 ID를 함께 로그에 넘긴다
- 사용자 요청을 처리하는 중에는 예상하지 못한 오류를 잡지 않는다. 409로 바꾸면 버그가 "처리 중"으로 보인다
- 테스트에서는 꺼져 있다(`mapmeet.scheduling.enabled=false`). 스케줄러 메서드를 직접 불러 검사한다. 예시: `ExpiredRefreshTokenCleanupScheduler`

## 페이징 쿼리
- Spring Data의 `Pageable`·`PageRequest`·`Page`·`Slice`를 쓰지 않는다. page·size를 int 그대로 받는다 (`PagingRuleTest`가 막는다)
- 기본은 count 쿼리 없이 다음 페이지 여부만 안다: `.offset(Paging.offset(page, size)).limit(Paging.fetchSize(size))`(size + 1개)로 자르고 `PagedResult.fromFetched(rows, page, size)`를 돌려준다
- 전체 개수가 꼭 필요한 화면(페이지 번호 버튼, 관리자 목록)만 `.limit(size)` + count 쿼리 후 `PagedResult.withTotal(rows, page, size, total)`. 무한 스크롤·지도 목록에는 count를 붙이지 않는다
