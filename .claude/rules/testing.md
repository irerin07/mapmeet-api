---
paths:
  - "src/test/**"
---

# 테스트 규칙

- 테스트는 H2나 목 DB가 아니라 Testcontainers의 실제 MySQL로 돈다. 하네스는 `src/test/java/com/mapmeet/api/support/`에 있다
- API·서비스 테스트: `IntegrationTestSupport`를 상속한다. 트랜잭션 없이 커밋되고, 테스트 뒤 `DatabaseCleaner`가 DELETE로 비운다. ID 번호는 1부터 다시 시작하지 않으니 테스트가 ID 값(1L 등)에 기대지 않는다
  - 예외: DB 결과가 아니라 "어떤 호출을 했는지"만 확인하는 테스트(예: `LoginServiceTest`, 없는 이메일에도 비밀번호 비교를 하는지)는 Spring 없이 Mockito 단위 테스트로 쓴다. 규칙의 허용·차단 결과는 여전히 통합 테스트로 검증한다
- 엔티티·리포지토리·Querydsl 테스트: `RepositoryTestSupport`를 상속한다. 테스트마다 롤백된다
- 테스트는 대상 클래스와 같은 패키지에 둔다 (API 테스트는 `domain/<도메인>/api`)
- 데이터는 `fixtures`(TestFixtures)로 만든다: `member()`, `admin()`, `place()`, `meeting(host)`, `requested(...)`, `approved(...)`, `find(...)`
- 인증 요청은 `.with(auth.as(member))`, 시간 규칙은 `clock.set(...)`, `clock.advance(...)`로 검증한다. 기본 시각은 2027-01-04 10:00
- 테스트 이름은 한국어로 규칙을 설명한다: `취소를_3번_한_모임에는_다시_신청할_수_없다()`
- 기획 규칙은 허용되는 경우와 막히는 경우를 각각 테스트한다. 경계값(정확히 3회, 마감 1분 전·후)을 테스트한다
- "없다"를 검사할 때 `jsonPath(...).doesNotExist()`는 값이 null인 키도 통과시킨다. 키 자체가 없어야 하면 응답 문자열을 검사한다
- 새 컨텍스트를 만드는 설정(@MockitoBean, @TestPropertySource)은 테스트를 느리게 하니 꼭 필요할 때만 쓴다
- 아키텍처 규칙(`LayerDependencyTest`, `PagingRuleTest`, `ResponseEnvelopeRuleTest`)이 깨지면 규칙을 고치지 말고 코드를 고친다
