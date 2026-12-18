---
name: new-migration
description: mapmeet-api의 DB 스키마를 바꿀 때(테이블·컬럼·인덱스·제약·트리거·프로시저 추가나 변경) 새 Flyway 마이그레이션을 만들고 엔티티·문서·테스트까지 맞추는 절차. 스키마 변경이 필요한 모든 작업에서 쓴다.
---

# 새 Flyway 마이그레이션

커밋된 `V*.sql`은 절대 고치지 않는다. 항상 새 파일을 추가한다.

1. **다음 번호 찾기**: `ls src/main/resources/db/migration/`에서 가장 큰 V 번호 + 1.
   파일 이름: `V{n}__영문_snake_설명.sql` (밑줄 두 개). 예: `V2__add_refresh_token_family.sql`
2. **SQL 작성** (MySQL 8.4):
   - 맨 위 주석에 왜 바꾸는지 기획 규칙과 함께 한국어로 쓴다.
   - 컬럼 추가는 기존 행이 있어도 통과하도록 `NULL` 허용이나 `DEFAULT`를 준다.
   - 제약 이름 규칙: `fk_테이블_대상`, `uk_테이블_내용`, `ck_테이블_내용`, `idx_테이블_컬럼`.
   - 트리거·프로시저는 `DELIMITER $$ ... $$ DELIMITER ;` 형식 (Flyway가 지원한다).
   - 문자셋은 `utf8mb4`, 엔진은 InnoDB.
3. **엔티티 맞추기**: 바뀐 컬럼을 엔티티에 반영한다. `columnDefinition`을 스키마와 똑같이 쓴다 (`ddl-auto: validate`).
4. **테스트 추가**: 새 제약·트리거마다 허용되는 경우와 막히는 경우를 `RepositoryTestSupport` 테스트로 검증한다.
5. **문서 갱신**: `docs/erd/ERD.md`의 다이어그램과 "기획 규칙이 스키마에 들어간 곳" 표, `docs/erd/erd.mmd`를 같이 고친다.
   다이어그램 라벨에는 따옴표를 쓰지 않는다 (Mermaid 11에서 문법 오류가 난다).
6. **검증**: `/verify` 스킬로 빌드 전체를 돌린다. `MapmeetApiApplicationTests`의 테이블·트리거·프로시저 개수 검사도 바뀐 값으로 고친다.
7. 사용자에게 바뀐 규칙, 기존 데이터에 미치는 영향, 운영 DB 적용 시 주의점(잠금, 소요 시간)을 보고한다.
