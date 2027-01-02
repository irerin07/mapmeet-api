---
name: new-migration
description: mapmeet-api의 DB 스키마를 바꿀 때(테이블·컬럼·인덱스·제약·트리거·프로시저 추가나 변경) 새 Flyway 마이그레이션을 만들고 엔티티·문서·테스트까지 맞추는 절차. 스키마 변경이 필요한 모든 작업에서 쓴다.
---

# 새 Flyway 마이그레이션

커밋된 `V*.sql`은 절대 고치지 않는다. 항상 새 파일을 추가한다.

1. **다음 번호 찾기**: `ls src/main/resources/db/migration/`에서 가장 큰 V 번호 + 1.
   파일 이름: `V{n}__영문_snake_설명.sql` (밑줄 두 개). 예: `V2__add_refresh_token_family.sql`
2. **SQL 작성** (MySQL 8.4):
   - 트리거·프로시저·함수·이벤트를 만들거나 고친다면, SQL을 쓰기 전에 Java로 하는 방법과 비교해 설명하고 사용자 승인을 받았는지 확인한다. 승인이 없으면 멈추고 묻는다.
   - 맨 위 주석에 왜 바꾸는지 기획 규칙과 함께 한국어로 쓴다.
   - 컬럼 추가는 기존 행이 있어도 통과하도록 `NULL` 허용이나 `DEFAULT`를 준다.
   - 제약 이름 규칙: `fk_테이블_대상`, `uk_테이블_내용`, `ck_테이블_내용`, `idx_테이블_컬럼`.
   - 트리거·프로시저는 `DELIMITER $$ ... $$ DELIMITER ;` 형식 (Flyway가 지원한다).
   - 문자셋은 `utf8mb4`, 엔진은 InnoDB.
   - 한도(최대 인원, 길이)나 상태 값을 바꾸면 같은 값을 담는 칸을 다른 테이블까지 모두 찾는다. 확인한 칸과 그대로 둔 이유를 맨 위 주석에 적는다 (V8이 정원을 넓히며 `cancel_request.eligible_count`를 빠뜨렸다).
3. **엔티티 맞추기**: 바뀐 컬럼을 엔티티에 반영한다. `columnDefinition`을 스키마와 똑같이 쓴다 (`ddl-auto: validate`).
4. **테스트 추가**: 새 제약·트리거마다 허용되는 경우와 막히는 경우를 `RepositoryTestSupport` 테스트로 검증한다.
5. **문서 갱신**: `docs/erd/ERD.md`의 다이어그램과 "기획 규칙이 스키마에 들어간 곳" 표, `docs/erd/erd.mmd`를 같이 고친다.
   다이어그램 라벨에는 따옴표를 쓰지 않는다 (Mermaid 11에서 문법 오류가 난다).
   `erd.mmd`가 바뀌었으면 `docs/erd/erd.svg`도 다시 만든다 (그림에 없는 칸·인덱스·트리거만 바뀌어 `erd.mmd`가 그대로면 건너뛴다). 저장소 루트에서 Bash로 실행한다:
   ```bash
   npm install --prefix build/mermaid --ignore-scripts --no-fund --no-audit @mermaid-js/mermaid-cli@12.2.0 puppeteer@25
   build/mermaid/node_modules/.bin/mmdc -i docs/erd/erd.mmd -o docs/erd/erd.svg -I erdsvg --no-font-embed \
     -c .claude/skills/new-migration/mermaid.json -p .claude/skills/new-migration/puppeteer.json
   ```
   - 도구는 git이 무시하는 `build/`에만 받는다. `--ignore-scripts`로 Chromium은 받지 않고 설치된 Chrome을 쓴다 (경로는 `puppeteer.json`)
   - 같은 명령에서 `-o`만 `build/mermaid/erd.png`로 바꿔 PNG를 만들고, 열어서 바뀐 표와 한글이 제대로 보이는지 눈으로 확인한다
   - `ERD.md`의 "erd.svg는 V{n}까지 반영한 그림입니다" 줄의 버전과 날짜를 고친다
6. **검증**: `/verify` 스킬로 빌드 전체를 돌린다. 테이블·트리거·프로시저를 추가하거나 이름을 바꾸거나 지웠으면 `MapmeetApiApplicationTests`의 이름 목록도 맞춘다 (새 이름은 목록에 넣지 않아도 테스트가 통과하니 빠뜨리지 않는다).
7. 사용자에게 바뀐 규칙, 기존 데이터에 미치는 영향, 운영 DB 적용 시 주의점(잠금, 소요 시간)을 보고한다.
