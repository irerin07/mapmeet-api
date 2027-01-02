---
paths:
  - "src/main/resources/db/**"
  - "docs/erd/**"
---

# 스키마 규칙

- 스키마는 Flyway로만 바꾼다. 절차는 `/new-migration` 스킬
- 커밋된 마이그레이션 파일은 절대 고치지 않는다 (훅이 막는다). 새 `V{n}__설명.sql`을 추가한다
- DB 제약(CHECK, UNIQUE)이 규칙의 마지막 방어선이다. 애플리케이션 검사가 있어도 DB 제약을 지우지 않는다
- 트리거·프로시저·함수·이벤트를 만들거나 고치기 전에 Java로 하는 방법과 비교해 설명하고 사용자 승인을 받는다. 재신청 제한 트리거는 승인 없이 들어왔다가 교착의 원인이 되어 없앴다 (2026-12-29 사용자 결정, V19)
- 트리거·프로시저가 막는 오류는 SIGNAL 메시지(`WITHDRAW_ACTIVE_MEETING`)로 구분한다
- `docs/erd/schema.sql`은 마이그레이션을 모은 설계 확인용 사본이다. 원본은 `src/main/resources/db/migration/`
