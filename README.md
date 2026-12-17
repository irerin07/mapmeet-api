# mapmeet-api

지도 기반 모임 앱 백엔드 (프로토타입).

## 구성

| 항목 | 버전 |
|---|---|
| Java | 21 |
| Spring Boot | 4.2.0 (Spring MVC, Security, Validation, Actuator) |
| 빌드 | Gradle 9.6.1 (Groovy DSL, wrapper 포함) |
| DB | MySQL 8.4, Spring Data JPA (Hibernate 7) |
| 마이그레이션 | Flyway (`src/main/resources/db/migration`) |
| 쿼리 | Querydsl 7.8 (OpenFeign 포크) |
| 인증 | JWT (JJWT 0.13.0), 비밀번호 bcrypt |
| 테스트 | JUnit 5, Testcontainers (MySQL 8.4) |

Querydsl은 원본(`com.querydsl` 5.x)이 유지보수가 멈춰 Spring Boot 4의 Hibernate 7과 맞지 않으므로, 같은 API를 이어서 관리하는 OpenFeign 포크(`io.github.openfeign.querydsl`)를 쓴다. 코드 생성기(`querydsl-apt`)가 7.8까지만 배포되어 있어 런타임도 7.8에 맞췄다.

## 로컬 실행

사전 준비: JDK 21, Docker Desktop.

```powershell
docker compose up -d
```

```powershell
.\gradlew.bat bootRun
```

- 기본 프로필은 `local`이다. DB 접속 정보는 `compose.yaml`과 같은 값이 기본값이고, 환경 변수 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`로 바꿀 수 있다.
- JWT 비밀키는 `application-local.yml`에 로컬 전용 값이 들어 있다. 운영에서는 반드시 환경 변수 `JWT_SECRET`(Base64, 256비트 이상)으로 넣는다.
- 8080 포트를 이미 다른 프로그램이 쓰고 있으면 포트를 바꿔 실행한다: `.\gradlew.bat bootRun --args='--server.port=8090'`

확인:

| 요청 | 기대 결과 |
|---|---|
| `GET /actuator/health` | `{"status":"UP"}` |
| `GET /api/categories` | 카테고리 4개 (로그인 불필요) |
| 그 밖의 `/api/**` | 토큰 없으면 401 |

## 테스트

```powershell
.\gradlew.bat test
```

Testcontainers가 MySQL 8.4 컨테이너를 띄워 Flyway 마이그레이션, 엔티티 검증, Querydsl 조회, 보안 설정을 실제 DB로 확인한다. Docker Desktop이 켜져 있어야 한다.

## 스키마 관리

- 스키마는 Flyway만 바꾼다. JPA는 `ddl-auto: validate`로 엔티티와 테이블이 맞는지만 확인한다.
- `V1__init_schema.sql`은 설계 단계에서 검증한 스키마(테이블 14개, 트리거 1개, 프로시저 2개)다. 이미 적용된 마이그레이션 파일은 고치지 말고 `V2__...sql`처럼 새 파일을 추가한다.
- 트리거·프로시저를 만들려면 MySQL에 `log_bin_trust_function_creators=1`이 필요하다(`compose.yaml`과 테스트 컨테이너에 설정됨). 운영 DB에도 같은 설정이 필요하다.

설계 문서는 `docs/erd/`에 있다 (ERD, 규칙 대응표, 스키마 검증 스크립트).

## 패키지 구조

```
com.mapmeet.api
├── config      Querydsl, Security 설정
├── security    JWT 발급·검증, 인증 필터
└── domain
    └── category  엔티티, Querydsl 리포지토리, API
```

## 아직 없는 것

- 카테고리 외 엔티티 (회원, 장소, 모임, 참가, 제재, 신고 등)
- 회원가입·로그인·토큰 재발급 API (`refresh_token` 테이블 사용)
- 공통 예외 응답 형식
