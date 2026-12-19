# 기본 프로필 없애기 체크리스트

백로그 "기본 프로필 local 없애기". 프로필을 빠뜨리고 띄우면 가짜 본인인증과 공개된 JWT 비밀키로 뜨는 위험을 막는다.
검사는 DB 마이그레이션(Flyway)보다 먼저 돌아야 하므로 `EnvironmentPostProcessor`(설정을 읽은 직후, 빈을 만들기 전)에 둔다.

- [x] C1. [단위] 활성 프로필 없이 실행하면 앱이 시작되지 않는다 (프로필을 주면 시작된다)
- [x] C2. [단위] application.yml에 기본 프로필(`spring.profiles.default`)이 없다
- [x] C3. 로컬 실행(`bootRun`)은 프로필을 안 주면 local로 실행하고, README·백로그를 맞춘다
- [ ] C4. PR 만들기 (요청 시)
