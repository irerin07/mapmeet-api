---
paths:
  - "src/main/java/**/*.java"
  - "src/test/java/**/*.java"
---

# Java 코드 모양

- 줄바꿈과 들여쓰기는 Spring Java Format(`./gradlew format`)에 맡긴다. 손으로 정렬하지 않는다 (record 컴포넌트 정렬 등은 `checkFormat`에서 걸린다)
- 다른 타입 안에 record·클래스를 중첩하지 않는다. 파일 하나에 타입 하나
- 개인정보(실명, 생년월일, 이메일, CI)는 로그에 남기지 않는다
- 메서드 안에서는 논리 단계마다 빈 줄로 나눈다 (포맷터는 빈 줄을 건드리지 않으므로 직접 지킨다)
  - 가드 블록(`if (...) { throw/return }`)이 끝나면 다음 문장 전에 빈 줄
  - 연달아 오는 `if` 블록 사이에 빈 줄
  - 앞에 다른 작업이 있으면 마지막 `return` 앞에 빈 줄. 블록 안에 `return` 한 줄뿐이면 넣지 않는다
  - 객체를 만드는 부분과 저장·사용하는 부분 사이에 빈 줄 (`Member.builder()...build();` → 빈 줄 → `save`)
  - 값을 구하고 바로 그 값을 검사 하나로 확인하면 한 단계로 보고 붙인다 (`String ciHash = ...;` 바로 다음 `if`). 뒤에 `if`가 여러 개 이어지거나 여러 단계에서 쓰는 값이면 선언 뒤에 빈 줄을 둔다
  - 예시: `SignupService.signup()`, `SignupService.duplicateError()`
