---
paths:
  - "src/main/java/com/mapmeet/api/domain/*/api/**"
  - "src/main/java/com/mapmeet/api/global/response/**"
  - "src/main/java/com/mapmeet/api/global/error/**"
---

# API 계층 규칙 (컨트롤러, 요청·응답 record)

## 응답 형식
- 성공은 `{"data": ...}`(단건은 객체, 목록은 배열), 오류는 `{"error": {...}}`다. 성공·실패는 HTTP 상태 코드로 정한다. 오류를 200으로 내보내지 않는다
- 컨트롤러는 `ApiResponse.of(dto)` / `ApiResponse.of(list)` / `ApiResponse.paged(result)`로 감싸서 돌려준다. 헤더·상태가 필요하면 `ResponseEntity<ApiResponse<…>>`, 본문이 없으면 `void`나 `ResponseEntity<Void>`. DTO를 그대로 반환하지 않는다 (`ResponseEnvelopeRuleTest`가 막는다)
- 조회 API에서 엔티티를 그대로 반환하지 않는다. 응답은 record DTO로 만든다. 컨트롤러가 서비스가 돌려준 엔티티를 응답 DTO로 바꾸는 것은 된다 (`CategoryResponse.from(category)`)
- 페이징 목록은 `page`(`PageInfo`: number(1부터)·size·hasNext, count한 목록만 totalElements)가 `data` 옆에 붙는다. 다른 값에서 계산되는 필드(totalPages, hasPrevious 등)는 넣지 않는다
- 요청한 검색 조건을 응답에 되돌려주지 않는다. 서버가 조건을 바꾸는(기본값 채움, 보정) API가 실제로 생기면 그때 정한다
- 다른 회원에게 보이는 회원 정보 응답(프로필, 참가자 목록, 채팅 작성자 등)에는 `role`에서 나온 운영자 표시를 함께 내려 화면이 닉네임 옆에 배지를 단다. 닉네임 금칙어는 두지 않는다

## 요청과 검증
- 요청·응답 DTO는 컨트롤러 안에 중첩하지 않고 `api` 패키지에 파일 하나씩 둔다 (`SignupRequest`, `SignupResponse`). 요청을 커맨드·도메인 값으로 바꾸는 메서드(`toCommand()`)는 DTO에 package-private으로 둔다
- 입력 형식(길이, 패턴)은 요청 record의 Bean Validation으로, DB 상태가 필요한 규칙은 서비스에서 검사한다
- 요청 문자열은 DB 컬럼 길이를 넘지 않게 `@Size`로 막는다. 넘으면 저장 단계에서 500이 된다
- 페이징 파라미터는 `page`·`size`를 각각 `int`로 받는다 (`Pageable` 금지). 선언은 `global.paging.Paging`의 Javadoc 예시를 그대로 쓴다. `page`는 1부터, `size`는 기본 20·최대 100. 범위 밖은 400 `VALIDATION_FAILED`, 숫자가 아니면 400 `INVALID_REQUEST`
- 페이징 응답은 `ApiResponse.paged(result.map(XResponse::from))`

## 오류
- 규칙 위반은 `ApiException(ErrorCode.X)`로 던진다. `GlobalExceptionHandler`가 `{"error": {code, message[, fieldErrors]}}`로 만든다. Spring Security의 401·403도 `SecurityErrorHandler`가 같은 핸들러로 넘긴다
- 새 오류는 `ErrorCode`에 상태와 사용자용 문장을 함께 추가한다
