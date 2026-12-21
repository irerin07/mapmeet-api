---
paths:
  - "src/main/java/com/mapmeet/api/domain/*/domain/**"
  - "src/main/java/com/mapmeet/api/domain/*/repository/**"
  - "src/main/java/com/mapmeet/api/domain/*/application/**"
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
- 같은 회원의 요청을 한 줄로 세워야 하면(개수를 세고 저장, 멱등키 확인) `MemberRepository.findByIdForUpdate`를 트랜잭션의 첫 조회로 부른다. 잠금은 3초까지만 기다린다. 한도를 넘어 생기는 `PessimisticLockingFailureException`은 409 `REQUEST_IN_PROGRESS`로 바꾼다 (`MeetingCreateService.lockHost`)
- 유니크 중복은 미리 조회하지 말고 제약 위반을 잡아 `ErrorCode`로 바꾼다 (동시에 들어오면 조회는 둘 다 통과한다)
- 외부 연동은 `application`에 인터페이스를 두고 `infra`가 구현한다 (예: `IdentityVerificationClient`)
- CI 원문은 저장하지 않는다. `CiHasher`(HMAC-SHA256) 결과만 저장·비교한다

## 페이징 쿼리
- Spring Data의 `Pageable`·`PageRequest`·`Page`·`Slice`를 쓰지 않는다. page·size를 int 그대로 받는다 (`PagingRuleTest`가 막는다)
- 기본은 count 쿼리 없이 다음 페이지 여부만 안다: `.offset(Paging.offset(page, size)).limit(Paging.fetchSize(size))`(size + 1개)로 자르고 `PagedResult.fromFetched(rows, page, size)`를 돌려준다
- 전체 개수가 꼭 필요한 화면(페이지 번호 버튼, 관리자 목록)만 `.limit(size)` + count 쿼리 후 `PagedResult.withTotal(rows, page, size, total)`. 무한 스크롤·지도 목록에는 count를 붙이지 않는다
