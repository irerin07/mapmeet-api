# 지도 기반 모임 앱 · ERD (프로토타입)

기준: 「지도 기반 모임 앱 1차 기획」 v1.9 · 2026-12-17 · DDL은 [schema.sql](schema.sql) (MySQL 8.0.16+)

테이블은 17개입니다. 프로토타입에서 제외한 기능 중 차단, 알림, 긍정 평가, 보증금은 테이블을 만들지 않았습니다. 대신 나중에 붙일 자리를 남겨 두었습니다(맨 아래 '확장').

## 다이어그램

![ERD](erd.svg)

> erd.svg는 V24까지 반영한 그림입니다 (2027-01-01, [erd.mmd](erd.mmd)에서 생성).

이미지가 보이지 않으면 아래 Mermaid 원본([erd.mmd](erd.mmd))을 쓰세요. 따옴표 없이 작성해 어느 Mermaid 뷰어에서도 그대로 그려집니다. 컬럼 설명은 [schema.sql](schema.sql)의 COMMENT에 있습니다.

```mermaid
erDiagram
    member ||--o{ refresh_token : 로그인
    member ||--o{ member_agreement : 가입_동의
    member ||--o| withdrawn_member_archive : 탈퇴_후_1년_보관
    member ||--o{ meeting : 방장
    member ||--o{ participation : 참가
    member ||--o{ chat_message : 작성
    member ||--o{ penalty_event : 위반
    member ||--o{ sanction : 제재
    member ||--o{ report : 신고
    member ||--o{ cancel_vote : 투표
    category ||--o{ category : 하위
    category ||--o{ meeting : 분류
    place ||--o{ meeting : 같은_장소_한_핀
    district ||--o{ place : 시군구_묶음_FK_없음
    province ||--o{ district : 코드_앞_2자리_FK_없음
    meeting ||--o{ participation : 참가자
    meeting ||--o{ chat_message : 채팅방
    meeting ||--o{ cancel_request : 방장_취소
    cancel_request ||--o{ cancel_vote : 동의
    participation ||--o{ penalty_event : 노쇼_늦은취소
    penalty_event |o--o{ sanction : 단계_제재
    report |o--o{ sanction : 영구정지_근거
    report }o--o| member : 대상_회원
    report }o--o| meeting : 대상_모임
    report }o--o| chat_message : 대상_메시지
    report }o--o| participation : 출석_이의

    member {
        BIGINT id PK
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR real_name
        ENUM gender
        DATE birth_date
        CHAR ci_hash UK
        VARCHAR nickname UK
        ENUM role
        ENUM verification_level
        ENUM status
        DATETIME restricted_until
        DATETIME create_restricted_until
        DATETIME withdrawn_at
    }

    withdrawn_member_archive {
        BIGINT member_id PK
        VARCHAR email
        VARCHAR real_name
        ENUM gender
        DATE birth_date
        VARCHAR nickname
        VARCHAR profile_image_url
        DATETIME withdrawn_at
        DATETIME purge_at
    }

    rejoin_restriction {
        BIGINT id PK
        CHAR ci_hash UK
        ENUM reason
        DATETIME expires_at
    }

    refresh_token {
        BIGINT id PK
        BIGINT member_id FK
        CHAR token_hash UK
        CHAR family_id
        DATETIME expires_at
        DATETIME used_at
    }

    member_agreement {
        BIGINT id PK
        BIGINT member_id FK
        ENUM type
        VARCHAR version
        DATETIME agreed_at
    }

    category {
        BIGINT id PK
        BIGINT parent_id FK
        VARCHAR code UK
        VARCHAR name
    }

    place {
        BIGINT id PK
        ENUM source
        VARCHAR source_id
        VARCHAR name
        CHAR district_code
        POINT location
        VARCHAR data_version
        BOOLEAN active
    }

    district {
        CHAR code PK
        VARCHAR province_name
        VARCHAR name
        DOUBLE latitude
        DOUBLE longitude
    }

    province {
        CHAR code PK
        VARCHAR name
        VARCHAR short_name
        DOUBLE latitude
        DOUBLE longitude
    }

    meeting {
        BIGINT id PK
        BIGINT host_id FK
        BIGINT place_id FK
        BIGINT category_id FK
        VARCHAR title
        DATETIME meet_at
        SMALLINT capacity
        SMALLINT approved_count
        ENUM join_type
        ENUM gender_condition
        SET age_bands
        DATETIME cancel_deadline_at
        DATETIME checkin_start_at
        DATETIME checkin_end_at
        ENUM status
        ENUM cancel_type
        DATETIME canceled_at
        DATETIME attendance_judged_at
        VARCHAR create_request_key UK
        CHAR create_request_hash
        DATETIME active_meet_at UK
    }

    participation {
        BIGINT id PK
        BIGINT meeting_id FK
        BIGINT member_id FK
        ENUM role
        ENUM status
        BOOLEAN auto_rejected
        BOOLEAN late_cancel
        ENUM attendance
        DATETIME checked_in_at
        SMALLINT checkin_distance_m
    }

    cancel_request {
        BIGINT id PK
        BIGINT meeting_id FK
        VARCHAR reason
        SMALLINT eligible_count
        ENUM status
        DATETIME expires_at
    }

    cancel_vote {
        BIGINT id PK
        BIGINT cancel_request_id FK
        BIGINT member_id FK
        BOOLEAN agree
    }

    chat_message {
        BIGINT id PK
        BIGINT meeting_id FK
        BIGINT sender_id FK
        VARCHAR content
        DATETIME hidden_at
    }

    penalty_event {
        BIGINT id PK
        BIGINT member_id FK
        BIGINT participation_id FK
        ENUM type
        DATETIME occurred_at
        DATETIME revoked_at
    }

    shedlock {
        VARCHAR name PK
        DATETIME lock_until
        DATETIME locked_at
        VARCHAR locked_by
    }

    sanction {
        BIGINT id PK
        BIGINT member_id FK
        BIGINT penalty_event_id FK
        BIGINT report_id FK
        ENUM type
        DATETIME starts_at
        DATETIME ends_at
        DATETIME revoked_at
    }

    report {
        BIGINT id PK
        BIGINT reporter_id FK
        ENUM type
        BIGINT target_member_id FK
        BIGINT target_meeting_id FK
        BIGINT target_message_id FK
        BIGINT target_participation_id FK
        ENUM status
        ENUM result
    }
```

`rejoin_restriction`은 회원과 FK로 잇지 않습니다. 탈퇴한 회원의 행과 관계없이 CI 해시만으로 재가입을 막기 때문입니다.

## 기획 규칙이 스키마에 들어간 곳

| 규칙 | 스키마 | 처리 방식 |
|---|---|---|
| CI 중복 가입 방지 | `member.ci_hash` UNIQUE | 원문 CI는 저장하지 않고 HMAC-SHA256만 저장 |
| 가입 동의 기록 | `member_agreement`, `uk_member_agreement` | 동의한 항목마다 한 행(약관 버전·동의 시각). 필수 4개(이용약관, 개인정보 수집·이용, 제재용 CI 보관, 위치정보) + 선택 1개(마케팅). 필수 누락 검사는 애플리케이션이 한다. 회원 행이 남으므로 탈퇴·파기 후에도 근거로 남는다 |
| 재가입 제한 1년/5년 | `rejoin_restriction` | 탈퇴 시 `member.ci_hash`를 비우고, 제재 이력이 있으면 여기로 옮김. 가입 때 두 테이블을 모두 조회. 끝난 행은 매일 04:20에 삭제(`EndedRejoinRestrictionCleanupScheduler`). 가입은 회원을 저장한 뒤에 제한을 확인해, 겹친 탈퇴가 남긴 제한도 막음 |
| 제재 이력 = 7일 이상 참가 제한 | `sanction.type IN (RESTRICT_7D, RESTRICT_30D)` 이면서 `revoked_at IS NULL` | 받은 시점은 따지지 않음. 경고만 받은 회원은 탈퇴 즉시 CI 파기. 개설 제한(`CREATE_RESTRICT_7D`)은 제재 이력이 아님 |
| 진행 중인 개설 제한은 끝날 때까지 재가입 제한 | `RejoinRestriction.onWithdrawal`, `rejoin_restriction.reason = CREATE_RESTRICTED` (Flyway V4) | 탈퇴 때 `member.create_restricted_until`이 탈퇴 시각보다 뒤면 CI를 그 시각까지 남김. 참가 제한 이력이나 영구 정지가 있으면 그 사유(1년·5년)만 남김. 참가자 없는 취소 3회의 24시간 개설 금지도 `create_restricted_until`에 쓰므로 같은 규칙으로 막힘 |
| 같은 장소 모임 묶기 | `meeting.place_id` | 지도 핀 = 진행 중 모임이 있는 `place` |
| 지도 영역 조회 | `place.location` SPATIAL | `MBRContains(영역, location)`과 보이는 `meeting`을 조인(`MeetingRepository.findPlacePins`). 장소 핀은 위도·경도 폭이 각각 0.3도까지인 영역만(`MapArea.fitsPlacePins`, 넘으면 400 `MAP_AREA_TOO_LARGE`). 좌표는 소수 7자리로 반올림 |
| 지도에 보이는 모임 | `meeting(status, checkin_end_at, cancel_deadline_at)` | 항상 숨김: 취소·종료, `checkin_end_at <= 지금`, 숨긴 장소(`place.active = FALSE`). '신청 가능만'(기본)이면 RECRUITING이면서 `cancel_deadline_at > 지금`만. 핀·장소 목록·시군구 묶음·시도 묶음·전체 목록·비회원 모임 수가 같은 조건(`MeetingConditions.visible`, 숨긴 장소는 `PlaceExpressions.active`)을 쓴다 (2026-12-21 지도에서 모임 찾기) |
| 카테고리·날짜 필터 | `meeting.category_id`, `meeting.meet_at` | 카테고리는 여러 개, 날짜는 집합 날짜의 기간(시작일 0시부터 종료일 끝까지, 한쪽만 가능). 핀·장소 목록·시군구 묶음·시도 묶음·전체 목록에 똑같이 적용하고(`MeetingConditions.visible`) 비회원 모임 수에는 쓰지 않는다 (2026-12-24 사용자 결정). 내 모임·지난 모임 목록도 같은 카테고리·날짜 조건을 쓴다(`MyMeetingConditions.matches`) |
| 전체 모임 목록 | `meeting.meet_at`, `place.district_code`, `district`, `province` | 전국의 보이는 모임을 집합 시각이 가까운 순(같으면 `meeting.id` 순)으로, 장소 이름과 시도·시군구를 붙여 준다(`MeetingRepository.findMeetings`). 시군구 코드가 없거나 폐지된 장소의 모임은 묶음과 달리 지역 이름 없이 나온다 (2026-12-24 사용자 결정) |
| 내 모임·지난 모임 목록 | `participation(member_id, role, status, attendance)`, `meeting(status, meet_at)` | 단계는 저장하지 않고 조회할 때 정한다(`MyMeetingConditions.phaseOrder`): 취소 = CANCELED, 완료 = ENDED이거나 `meet_at + 48시간 <= 지금`(자동 종료 작업이 상태를 바꾸기 전에도), 진행중 = `meet_at <= 지금`, 나머지는 모집중(FULL·신청 마감 포함). 내 모임은 방장 행과 APPROVED 참가 행, 신청 마감 전인 REQUESTED 참가 행을 진행중·모집중(가까운 순)·완료·취소(최근 순)로, 지난 모임은 방장 행과 APPROVED 참가 행 중 완료·취소를 최근 순으로 준다(`ParticipationRepository.findMyMeetings`·`findPastMeetings`). 숨긴 장소의 모임도 나온다. 개설 3개 제한의 '진행 중 모임'(`checkin_end_at > 지금`)과는 다른 구분이다 (2026-12-25 사용자 결정) |
| 지도 축소 시 시군구 묶음 | `district` (Flyway V10, V11에서 `sigungu`→`district`로 이름 변경), `place.district_code` | 시군구마다 이름·보이는 모임 수·고정 대표 위치(`district.latitude/longitude`, V13: 국토지리정보원 국가기본도 시군구구역경계 2026-07에서 계산한 경계 안의 점, CC BY). 대표 위치가 없는 새 구 6개(서해구·검단구·화성시 4개 구)는 보이는 모임이 있는 장소들의 평균 위치. 시군구 표는 법정동코드 전체자료(code.go.kr, 2026-11-25)의 현존 시군구 269행에서 구가 있는 시 13개를 뺀 256행(V12). 묶음은 가장 작은 시군구 단위다. `place.district_code`에 FK를 걸지 않아, 코드가 없거나 폐지된 옛 코드인 장소는 묶음에서만 빠진다 |
| 지도를 넓게 축소할 때 시도 묶음 | `province` (V16), `district.code` 앞 2자리 | 시도마다 이름·짧은 이름·보이는 모임 수·고정 대표 위치. 대표 위치는 시도 안 시군구 하나의 대표 위치(V13)를 그대로 쓴다. 지도 폭 1.5도부터 쓰는 것은 화면이 정하고 서버는 폭을 검사하지 않는다 (2026-12-23 사용자 결정). 시군구 묶음에서 빠지는 장소는 여기서도 빠진다 |
| 장소 검색 | `place.location` SPATIAL, `place.name` | 지도 영역 안에서 이름에 검색어의 단어가 모두 들어간 장소를 지도 중심에서 가까운 순으로(`PlaceQueryRepository.search`). 숨긴 장소(`active = FALSE`) 제외. 장소 핀과 달리 영역 폭 제한이 없다. SPATIAL 인덱스는 후보를 줄이는 데만 쓰고(폭 10도까지, `MapArea.fitsPolygon`) 영역 안인지는 위도·경도로 정한다: 4326 다각형의 변은 곡면을 따라 휘어 넓은 영역에서는 네모와 달라진다. 이름은 `LIKE`로 비교한다. FULLTEXT(ngram) 인덱스 `ftx_place_name`은 'TAXI'(불용어), 'KT&G'(기호) 같은 이름을 찾지 못해 쓰지 않는다 (2026-12-23 MySQL 8.4에서 확인) |
| 상가정보 분기 재적재 | `place(source, source_id)` UNIQUE, `active` | upsert. 원본에서 사라진 장소는 삭제하지 않고 `active = FALSE` |
| 비회원 지역별·카테고리별 모임 수 | `place.district_code`, `district`, `meeting.category_id` | 시군구마다 카테고리별 수(`MeetingRepository.countByDistrictAndCategory`). 회원 지도와 같은 조건(`MeetingConditions.visible`)으로 '신청 가능만' 세고 끄는 옵션은 없다. 위치는 주지 않는다: 대표 위치가 없는 새 구는 모임 장소의 평균 위치를 쓰므로, 장소가 하나면 그 좌표가 드러난다 (2026-12-24 결정) |
| 진행 중 모임 1인당 3개 | `meeting(host_id, status)` 인덱스 | 생성 시 `member` 행을 `FOR UPDATE`로 잠근 뒤 RECRUITING·FULL이면서 `checkin_end_at > 지금`인 모임 수를 확인(`MeetingRepository.countActiveHostedMeetings`). 방장이 종료를 누르지 않아 자동 종료(48시간)를 기다리는 모임은 세지 않음. 잠금은 `MemberRepository.findByIdForUpdate`(트랜잭션의 첫 조회). 잠금 대기는 3초까지만(그 조회 동안만 연결의 `innodb_lock_wait_timeout`을 3으로 줄였다가 되돌림, MySQL은 쿼리별 대기 시간을 지원하지 않음). 넘으면 409 `REQUEST_IN_PROGRESS`. 한 방장의 모임 행은 `host_id`로 충분히 좁혀지므로 인덱스에 `checkin_end_at`을 더하지 않음 (모임 개설 기능에서 판단) |
| 모임 중복 개설 방지 | `uk_meeting_host_create_request_key` (`host_id`, `create_request_key`) | 2026-12-21 결정. 화면이 개설 화면마다 만든 UUID를 `Idempotency-Key` 헤더로 보낸다. 서비스가 `member` 행을 잠근 뒤 같은 방장·같은 키의 모임을 찾으면 새로 만들지 않고 그 모임 ID를 돌려준다(내용이 처음과 같을 때. 다르면 아래 줄. 3개 제한 등 다른 검사보다 먼저). 유니크 제약이 마지막 안전장치. 키 없는 옛 모임은 NULL |
| 같은 멱등키로 바뀐 내용 거절 | `meeting.create_request_hash` (Flyway V23), `Meeting.isCreatedFrom` | 2026-12-30 결정. 같은 키로 온 요청의 내용 해시(SHA-256)가 처음과 다르면 모임을 만들지도 고치지도 않고 422 `IDEMPOTENCY_KEY_REUSED`로 답한다. 모임은 나중에 고칠 수 있어 지금 값이 아니라 처음 요청의 해시와 비교한다. 비교는 앱이 하고 DB 제약은 없다. V23 전 모임은 NULL이라 비교하지 않고 그 모임 ID를 돌려준다 |
| 방장 같은 시각 중복 개설 금지 | `uk_meeting_active_meet_at` (`active_meet_at`, `host_id`) (Flyway V22) | 2026-12-21 결정. 방장은 같은 집합 시각(`meet_at`)에 모집중·마감 모임을 둘 가질 수 없다(장소 무관, 다른 기기에서 각각 연 경우 포함). 먼저 `MeetingRepository.existsActiveHostedMeetingAt`으로 확인하고, 동시에 열거나 고쳐 겹치면 유니크 제약이 막는다. `active_meet_at`은 진행 중일 때만 집합 시각이고 종료·취소되면 NULL이다. 시각이 다른 겹침(19:00과 19:30)은 모임에 종료 예정 시각이 없어 막지 않음(백로그) |
| 모임 제목 | `meeting.title` VARCHAR(100) NOT NULL | 필수, 30자까지 (2026-12-20 결정). 길이는 요청 검사에서 막고, 컬럼은 여유를 둠 |
| 모임 개설 시간 범위 | `cancel_deadline_at`, `checkin_start_at`, `checkin_end_at`, `meet_at` | 2026-12-20 결정. 방장이 신청 마감을 집합 1~24시간 전(정수 시간)으로 정함. 체크인은 집합 0~60분 전부터 10~60분 뒤까지, 10분 단위. 신청 마감 시각이 지금보다 뒤여야 하고, 집합 날짜는 오늘 + 2개월 날짜까지(달 끝은 그 달 마지막 날, 예: 12/31 → 2/28). 애플리케이션에서 검사 |
| 방장의 참가 조건 | `gender_condition`, `age_bands` | 2026-12-20 결정. 방장도 자기 모임의 성별·연령 조건에 맞아야 개설 가능. 조건 없음(ANY, 연령대 비움)도 가능. 연령대는 모임 날짜 기준 만 나이로 판정(2026-12-21 결정) |
| 정원 범위 | `meeting.capacity`, `ck_meeting_capacity` | 방장이 정함(방장 포함). 2~999명 또는 '제한 없음'(2026-12-20 결정). 제한 없는 모임은 마감(FULL)이 되지 않음. 제한 없음은 `capacity = NULL`, 두 컬럼은 SMALLINT UNSIGNED이고 `ck_meeting_capacity`가 `capacity IS NULL OR capacity BETWEEN 2 AND 999`를 지킴 (Flyway V8) |
| 정원(방장 포함) 동시성 | `meeting.approved_count` | `UPDATE meeting SET approved_count = approved_count + 1 WHERE id = ? AND (capacity IS NULL OR approved_count < capacity)`. 영향 행이 0이면 정원 초과. 방장은 생성 시 HOST 참가 행과 함께 1로 시작. 같은 UPDATE가 마지막 자리를 채우면 상태를 FULL로 바꾼다(`MeetingRepository.takeSeat`). 승인과 바로 입장이 함께 쓰고, 신청·승인·승인된 참가의 취소는 모임 행을 잠근다(`MeetingLock`). 승인제 신청은 모임을 바꾸지 않아 공유 잠금이라 신청자끼리 기다리지 않는다. 신청은 회원 행도 공유 잠금으로 읽고, 전에 신청한 적이 있는 모임이면 연타끼리 교착이 나지 않게 회원 행을 혼자 잠근다. 거절과 승인 대기 신청의 취소는 잠그지 않고 "아직 승인 대기일 때만" 바꾸는 UPDATE로 처리(`ParticipationDecisionRepository`). 회원 행도 잠그면 모임 → 회원 순 |
| 신청 마감 = 취소 기한 | `meeting.cancel_deadline_at` | 마감이 지나면 신청과 방장의 승인·거절을 거부하고(자동 거절 작업이 돌기 전이어도), 1분마다 도는 작업이 REQUESTED 상태를 REJECTED로 바꿈(`auto_rejected = TRUE`, `idx_participation_status_meeting` V17). 신청마다 "아직 승인 대기이고 마감이 지났을 때만" 바꾸는 UPDATE로 거절하고, 다른 요청이 잡고 있는 신청은 다음 실행에서 처리. 신청자가 탈퇴했어도 거절. 마감이 지난 모임의 일정을 바꾸면 남은 신청을 먼저 자동 거절하고, 다른 요청의 잠금 때문에 다 거절하지 못했으면 409 `REQUEST_IN_PROGRESS`로 바꾸지 않음(2026-12-27). 신청 마감은 모임 상태로 저장하지 않음: 마감 뒤에도 RECRUITING·FULL 그대로이고, 화면의 '신청 마감'과 모집 중 모임 조회는 `cancel_deadline_at > 지금`으로 판단(`Meeting.isApplicationClosed`) |
| 늦은 취소 | `participation.late_cancel`, `penalty_event(LATE_CANCEL)` | 승인된 참가자가 기한(신청 마감 시각)부터 취소하면 같은 트랜잭션에서 두 곳에 기록. 모임은 `LateCancelRecorder`만 알고 제재 도메인이 구현한다(도메인 순환 참조 방지) |
| 참가 취소 | `participation(status, canceled_at)`, `meeting.approved_count` | 집합 10분 전까지만 가능하고, 그 시각이 되면 거부한다(`Meeting.isParticipationCancelableAt`, 2026-12-26 사용자 결정). 신청 마감이 지난 승인 대기 신청은 자동 거절 작업이 돌기 전이어도 거절된 것으로 보고 취소를 거부한다. 승인된 참가를 취소하면 승인 인원을 1명 내리고 FULL이면 RECRUITING으로 되돌린다(`MeetingRepository.releaseSeat`). 방장은 이 방법으로 취소할 수 없다. 승인된 참가의 취소만 모임 행을 잠그고, 승인 대기 신청의 취소는 "아직 승인 대기일 때만" 바꾸는 UPDATE로 처리한다 |
| 모임 수정 범위 | 스키마 제약 없음 | 방장만, RECRUITING·FULL이면서 `meet_at > 지금`일 때만(`Meeting.isEditableAt`, 2026-12-25 사용자 결정). 승인 참가자가 없으면 모든 항목, 있으면 `description`, `capacity`(NULL 또는 ≥ `approved_count`)만 수정 허용. 승인 대기 신청은 그대로 두고, 바뀐 조건에 맞는지는 승인할 때 검사한다. 수정하면 `capacity`와 `approved_count`로 RECRUITING·FULL을 다시 정한다. 일정·장소·카테고리는 바꿀 때만 개설과 같은 검사를 한다. 승인이 끼어들어 `approved_count`를 옛 값으로 덮어쓰지 않도록 모임 행을 잠근다(`MeetingLock`). 3초까지만 기다리고, 넘으면 409 `REQUEST_IN_PROGRESS` |
| 체크인 가능 시간 | `checkin_start_at`, `checkin_end_at`, `ck_meeting_checkin_window` | 집합 시간을 포함해야 하고, 집합 시간과의 차이가 10분 단위여야 함 (DB가 거부) |
| QR 30초 갱신 | 테이블 없음 | `HMAC(meeting_id, 30초 구간 번호)`로 서버가 무상태 검증 |
| 위치 확인 | `participation.checkin_distance_m` | 좌표 원본 대신 거리만 남겨 위치정보 보관 부담을 줄임 |
| 노쇼 판정 | `checkin_end_at`, `attendance_judged_at` | 스케줄러가 마감된 모임을 처리하고 완료 시각을 기록해 중복 실행을 막음. 방장 미체크인이면 방장만 HOST_NO_SHOW. 그 모임의 승인된 참가자는 `attendance = HOST_ABSENT`(방장 불참, Flyway V7)로 기록하고 참석 횟수·노쇼 어디에도 세지 않음 |
| 이의 제기 | `report(type = ATTENDANCE_APPEAL)` | 접수하면 `attendance = APPEALING`. 인정하면 `CORRECTED`로 바꾸고 `penalty_event`·`sanction`에 `revoked_at`. 기한(마감 후 48시간)은 애플리케이션에서 검증. 방장 이의가 인정돼도 `HOST_ABSENT` 참가자는 그대로이고, 실제로 온 참가자는 각자 이 이의로 `CORRECTED`가 됨 |
| 단계 제재 | `penalty_event` → `sanction` | 최근 90일, `revoked_at IS NULL`, 노쇼 + 방장 노쇼 + 취소 이의 인정(`HOST_CANCEL`) + ⌊늦은 취소 ÷ 3⌋ 횟수로 단계를 정함. 제한 종료 시각은 `member.restricted_until`에 캐시. 4회 이상이면 그때마다 30일 제한, 5회째부터는 30일 제한과 함께 영구 정지 후보로 운영자 검토 건을 만듦(2026-12-20 결정, 검토 건의 스키마는 미정: `docs/backlog.md`) |
| 방장 1명 | `participation.host_meeting_id` UNIQUE, `ck_participation_host` | 모임당 HOST 행 1개. HOST 행은 APPROVED·CANCELED만 가능 |
| 참가자 없는 모임의 방장 취소 | `meeting(status, cancel_type, canceled_at)`, `participation(status)` | 방장만, RECRUITING·FULL이고 `meet_at + 48시간 > 지금`이면 취소(`NO_PARTICIPANTS`). 48시간이 되면 자동 종료 작업이 돌기 전이어도 거부한다(`Meeting.isCancelableAt`, 2026-12-27 사용자 결정). 승인된 참가자가 있거나 승인 대기 신청이 있으면 거부하고, 대기 신청은 방장이 먼저 거절해야 한다(2026-12-27 사용자 결정). 신청 마감이 지난 대기 신청은 먼저 자동 거절하고, 다른 요청의 잠금 때문에 다 거절하지 못했으면 409 `REQUEST_IN_PROGRESS`. 이 거절은 방장의 요청일 때만 한다. 모임 행만 잠근다(`MeetingCancelService`) |
| 방장 취소 과반수 동의 | `cancel_request`, `cancel_vote`, `uk_cancel_request_pending` | 모임당 진행 중(PENDING) 요청은 1개, 1인 1표. 집합 시각 전까지만 요청. 동의 = 명시적 동의 + 2시간 무응답. 집합까지 2시간 10분이 안 남았으면 집합 시각에 끝나고, 이때의 무응답은 동의로 세지 않아 거절된다. 10분은 끝내는 작업이 집합 전에 돌 시간이다. 집합 전에 끝난 요청도 끝내는 작업이 집합 시각이나 그 뒤에 돌면 거절한다(`CancelRequest.settle`). 과반은 `eligible_count`(요청할 때의 기록)가 아니라 **지금 승인된 참가자**(방장 제외)로 센다: 나간 사람은 표와 대상에서 빠지고, 모두 나가면 거절로 닫는다(`CancelRequestRepository.tally`, `CancelTally`). 동의가 과반이면 즉시 승인해 모임을 취소하고(`AGREED`) 남은 대기 신청은 자동 거절(`auto_rejected`), 반대가 과반이거나 모두 투표했는데 동수이면 즉시 거절. 요청 중에는 신청과 승인을 막고 거절과 참가 취소는 막지 않는다. 시간이 다 된 요청은 1분마다 도는 작업이 끝내고, 그 전에 참가자가 나가거나 방장이 다시 요청하면 먼저 끝낸다(`CancelRequestExpiryService`). 표를 세는 처리는 모두 모임 행을 잠근다 (2027-01-01 사용자 결정) |
| 방장 종료 | `meeting(status, ended_at)`, `meeting.checkin_end_at` | 방장은 체크인 마감 시각부터 종료할 수 있다(`Meeting.isEndableAt`, 2026-12-27 사용자 결정). 종료해도 노쇼 판정 대상에서 빠지면 안 되므로, 판정은 `status`가 아니라 `attendance_judged_at`으로 고른다 |
| 자동 종료 | `meeting.meet_at`, `idx_meeting_status_meet` | 10분마다 도는 작업이 `meet_at + 48시간`이 된 진행 중 모임을 ENDED로 바꿈(`Meeting.autoEndCutoff`). 모임마다 "아직 진행 중일 때만" 바꾸는 UPDATE 한 번으로 처리(`MeetingRepository.endActive`) |
| 신청 이력 보존 | `participation` 신청 1번 = 1행, `uk_participation_active` | 거절·취소 뒤 재신청하면 새 행(허용 범위는 아래 재신청 제한). 진행 중(REQUESTED·APPROVED) 기록만 회원·모임당 1개. 스팸 판단과 이의 검토 때 지난 신청을 조회 |
| 재신청 제한 | 스키마 제약 없음 | 거절된 모임에는 재신청 불가(`REAPPLY_REJECTED`). 같은 모임 취소는 3회까지, 3회 취소 뒤 재신청 불가(`REAPPLY_CANCEL_LIMIT`). 신청 서비스가 신청을 먼저 넣고 같은 트랜잭션에서 검사해, 안 되면 넣은 것도 되돌린다(`ParticipationApplyService`, `ApplicationHistory`). 진행 중 신청은 하나뿐이라는 제약(`uk_participation_active`)이 같은 회원의 다른 신청을 막아 검사하는 사이 이력이 바뀌지 않는다. DB는 막지 않으니 신청을 저장하는 코드는 이 서비스를 거친다(신청을 만드는 메서드를 다른 코드가 부르는지는 `ParticipationRequestRuleTest`가 검사하고, SQL로 직접 넣는 코드는 리뷰로 지킨다). 같은 규칙을 지키던 트리거는 서로 다른 모임의 동시 신청에 교착을 일으켜 없앴다(2026-12-29 사용자 결정, Flyway V19). 막는 것은 방장이 거절한 경우뿐이다. 자동 거절(`auto_rejected = TRUE`)된 회원은 재신청할 수 있다(2026-12-27 사용자 결정, Flyway V17) |
| 제재를 받은 신청자의 승인 | 스키마 제약 없음 | 신청한 뒤 참가 제한(`restricted_until > 지금`)이나 영구 정지에 걸린 회원은 승인하지 못하고 REQUESTED로 남긴다. 마감 전에 제한이 풀리면 승인할 수 있다. 방장에게는 이유를 알리지 않는다(`APPLICANT_NOT_AVAILABLE`). 바로 입장은 신청할 때 검사한다 (2026-12-25 사용자 결정) |
| 숨긴 장소의 모임 신청 | `place.active` | 새 신청은 거부한다(`MEETING_PLACE_HIDDEN`). 모임은 그대로 진행되고, 이미 들어온 신청의 승인·거절은 막지 않는다 (2026-12-25 사용자 결정) |
| 신청자 목록에 보이는 정보 | `participation(status, requested_at)`, `member` | 방장만. 닉네임, 운영자 표시, 사진, 소개, 신청 시각만 준다. 성별·나이는 본인인증 정보라 주지 않고, 조건은 서버가 검사한다 (2026-12-25 사용자 결정) |
| 과도한 생성·취소 | `meeting.cancel_type`, `ck_meeting_cancel`, `member.create_restricted_until`, `sanction(CREATE_RESTRICT_7D)` | 취소 유형(참가자 없음·동의·운영자)을 반드시 기록. 참가자 없는 취소가 최근 24시간 3회면 마지막 취소 + 24시간까지 개설 불가(`sanction` 행은 만들지 않고, 종료 시각을 `create_restricted_until`에 씀. 이미 더 늦은 값이 있으면 유지: `MemberRestrictionRepository.restrictCreateUntil`). 횟수를 세려고 잠그지 않으므로, 여러 모임을 동시에 취소하면 제한이 걸리지 않을 수 있다. 24시간 안에 다시 취소하면 그때 걸린다(2026-12-29 사용자 결정). 동의 취소가 최근 30일 3회면 마지막 취소부터 7일 동안 개설만 제한(단계 제재와 별도). 종료 시각은 같은 칸에 쓰고 `sanction` 행도 남긴다(`CancelRequestSettler`, `CreateRestrictionRecorder`를 제재 도메인이 구현). 취소 이의가 인정되면 방장 참가 행에 `HOST_CANCEL` 1건(한 모임 1회) |
| 탈퇴 처리 | `MemberWithdrawer` (프로시저는 Flyway V25에서 삭제), `withdrawn_member_archive`, `ck_member_profile` | 이메일·실명·성별·생년월일·닉네임·프로필 사진은 보관 테이블로 옮겨 1년 보관(운영자만 조회, 사진 파일도 파기 때 함께 삭제). 회원 행은 비우고 화면에는 '탈퇴한 회원'. 소개·비밀번호·CI·리프레시 토큰은 즉시 삭제(CI는 제재 이력이 있으면 재가입 제한 테이블로). 참가·출석·모임·채팅 기록은 유지. 탈퇴할 때 비밀번호를 다시 확인한다 (2027-01-02 사용자 결정). 남은 액세스 토큰은 요청마다 회원 상태를 확인해 탈퇴는 401, 영구 정지는 403으로 막는다 |
| 탈퇴 1년 뒤 파기 | `WithdrawnMemberPurgeScheduler`, `MemberPurgeService` (프로시저는 Flyway V25에서 삭제) | 매일 04:10에 `purge_at`이 된 회원을 한 명씩 파기. 보관 개인정보, 위반·제재 기록, 처리가 끝난 관련 신고를 삭제. 처리 중인 신고는 남기고, 처리가 끝나면 다음 실행 때 지움(보관 정보가 없는 탈퇴 회원의 처리된 신고를 찾는다). 지워지는 신고를 근거로 한 다른 회원의 제재는 근거 링크만 끊고 유지 |
| 탈퇴 조건 | `participation(member_id, status)` | 참가한 모임 중 RECRUITING·FULL 상태에서 REQUESTED·APPROVED인 것이 하나라도 있으면 거부. 신청 마감이 지났지만 아직 자동 거절되지 않은 신청과, 집합 48시간이 지났지만 아직 자동 종료되지 않은 모임은 막지 않는다 (2027-01-02 사용자 결정). 회원 행부터 잠근 뒤 확인해, 겹친 신청이 끝나길 기다렸다가 판단한다(`MemberLock.lockActive`). 마감이 지난 신청이 있는 모임만 회원보다 먼저 공유 잠금으로 잡아, 마감 전에 온 승인이 그 신청을 나중에 승인하지 못하게 한다. 그 밖의 모임과 참가는 잠그지 않는다 |
| 신고 대상 1개 | `ck_report_one_target` | 대상 FK 4개 중 정확히 하나만 채움 |
| 이의 종류별 대상 | `ck_report_type_target` | 출석 이의는 참가 행, 취소 이의는 모임이 대상 |
| 이의 1회 | `uk_report_attendance_appeal`, `uk_report_cancel_appeal` | 참가 1건당 출석 이의 1번, 참가자 1명당 모임 취소 이의 1번 |
| 리프레시 토큰 회전 | `refresh_token.family_id`, `used_at`, `uk_refresh_token_hash` (Flyway V3) | 재발급할 때마다 같은 묶음에 새 토큰(만료는 그때부터 14일, 연장형)을 만들고 옛 토큰은 `used_at`을 남김. 이미 쓴 토큰이 다시 오면 탈취로 보고 묶음 전체 삭제. 로그아웃도 묶음 단위라 다른 기기 로그인은 유지. 사용된 토큰도 만료 전까지는 재사용 감지에 필요해서 지우지 않음. 사용 표시는 `used_at IS NULL` 조건부 UPDATE라, 같은 토큰으로 동시에 재발급하면 늦은 요청이 재사용으로 처리되어 먼저 받은 새 토큰까지 묶음 전체가 무효가 됨(앱은 재발급을 한 번에 하나씩 보내야 함). 재발급은 비밀번호 재설정·탈퇴와 같은 회원 행 → 토큰 행 순으로 잠금 |
| 만료 토큰 정리 | `refresh_token.expires_at`, `idx_refresh_token_expires_at` (Flyway V14) | 매일 04:00(Asia/Seoul)에 만료 시각이 됐거나 지난 행을 지움. 쓴 토큰도 만료 전이면 남김. 인덱스가 없으면 지우는 동안 모든 행이 잠겨 로그인·재발급이 기다림 |
| 주기 작업 중복 실행 방지 | `shedlock` (Flyway V15) | 서버가 여러 대여도 한 작업은 한 서버에서만 돎(ShedLock). 이 표의 시각만 UTC. 잠금은 최대 시간이 지나면 풀리므로 작업은 두 번 돌아도 결과가 같게 만듦. 행을 직접 지우면 앱을 다시 띄울 때까지 그 작업이 돌지 않음 |
| 로그인 | `member.email`(ci 콜레이션), `member.status`, `password_hash` | 이메일은 앞뒤 공백을 지우고 소문자로 비교. 틀린 비밀번호와 없는 이메일은 같은 401(없는 이메일도 bcrypt 비교를 해서 응답 시간 차이를 없앰). 비밀번호가 맞을 때만 영구 정지(`BANNED`)를 403으로 알림. 7일·30일 기간 제한 회원은 로그인 가능. 탈퇴 회원은 이메일이 비워져 로그인 불가. 가입하면 바로 로그인된 상태(토큰 발급). 비밀번호를 비교한 뒤 토큰을 저장하기 직전에 회원 행을 공유 잠금으로 읽어 비밀번호가 그대로인지 다시 확인하고, 그사이 재설정됐으면 401(`MemberLock.lockLatestShared`) |
| 비밀번호 재설정 | `member.ci_hash` UNIQUE, `refresh_token.member_id` | 이메일은 받지 않고 본인인증(10분 안) 결과의 CI 해시로 회원을 찾음. 없으면(미가입·탈퇴) 404. 영구 정지 회원은 본인이 확인됐으므로 403으로 알리고 바꾸지 않음. 새 비밀번호는 가입과 같은 형식이고, 이메일·지금 비밀번호와 같으면 400. 바꾸면 그 회원의 리프레시 토큰을 모두 지움(모든 기기 로그아웃, 액세스 토큰은 만료까지 유효). 활동 중이고 비밀번호가 비교한 값 그대로일 때만 바꾸는 조건부 UPDATE라, 해시를 계산하는 사이 탈퇴했으면 404, 영구 정지됐으면 403, 다른 재설정이 끝났으면 409 |
| 제재 기간 | `ck_sanction_period` | 7일·30일 제한은 종료 시각 필수, 경고·영구 정지는 종료 시각 없음 |

## 실행 검증 (MySQL 8.4.8, 2026-12-17)

Docker의 MySQL 8 컨테이너에 [schema.sql](schema.sql)을 적용했습니다. 테이블 14개, FK 25개, CHECK 9개가 오류 없이 생성됐고, 한글 초기 데이터도 정상 저장됐습니다. 이후 추가한 `member_agreement`(Flyway V2)와 `refresh_token`의 `family_id`·`used_at`(Flyway V3)은 이 스크립트가 아니라 통합 테스트(`MapmeetApiApplicationTests` 테이블 15개, `EntityMappingTest` 컬럼 매핑)로 확인합니다.

[verify_schema.py](verify_schema.py)로 데이터를 넣어 규칙 64개를 검사했고 **64개 모두 통과**했습니다(2027-01-02에 탈퇴·파기 프로시저 검사를 Java 테스트로 옮기고 다시 확인). 거부 테스트 25개는 모두 의도한 제약에 막힌 것을 오류 메시지로 확인했습니다. 매번 빈 DB에서 다시 시작합니다.

| 영역 | 확인한 것 |
|---|---|
| 회원 | CI 중복 가입 거부, 탈퇴 회원(CI NULL)은 여러 명 허용 |
| 장소 | 위도·경도 순서로 적재, 순서를 뒤집으면 거부, 원본 레코드 중복 거부, 반경 3km 검색, ngram 한글 검색 |
| 모임 | 체크인 10분 단위·집합 시간 포함 검사, 정원 2 미만 거부, 없는 연령대 값 거부, 진행 중 모임 수 집계 |
| 참가·정원 | 방장 행 1개, 진행 중 신청이 있으면 중복 신청 거부, 다른 모임 신청은 영향 없음, 같은 모임 늦은 취소 2번 모두 기록, FK 검사, 조건부 UPDATE로 정원 3/3 이후 승인 0건, 정원 초과 직접 갱신 거부 |
| 방장 취소 | 진행 중 요청 1개, 재투표 거부, 부결 후 새 요청 가능 |
| 제재 | 노쇼 중복 기록 거부, 90일 환산(노쇼 + ⌊늦은 취소 ÷ 3⌋), 이의 인정 후 환산 0, 제재 기간 규칙 |
| 과도한 생성·취소 | 취소 유형 없는 취소 거부, 24시간 참가자 없는 취소 3회와 개설 가능 시각 계산, 30일 동의 취소 3회 집계, 개설 제한 7일(참가 제한과 별도), 취소 이의 인정 1회 환산과 중복 거부 |
| 탈퇴 | 탈퇴 아닌 회원의 개인정보 비우기 거부. 탈퇴와 파기는 앱 코드가 하므로 Java 테스트(`WithdrawalApiTest`, `WithdrawnMemberPurgeTest`)가 확인한다 |
| 신고·이의 | 대상 1개, 이의 종류별 대상, 출석·취소 이의 1회 제한, 메시지 신고, 신고 근거 영구 정지 |

**DB로 막지 않고 애플리케이션이 지켜야 하는 것:** 진행 중 모임 3개 제한, 재신청 제한(거절된 모임, 같은 모임 취소 3회), 신청 마감 후 자동 거절, 모임 수정 범위, 이의 기한 48시간, 2시간 무응답 = 동의, 투표자가 승인 참가자인지 확인, 성별·연령 조건 검사.

`ST_Distance_Sphere`만으로는 SPATIAL 인덱스를 타지 않습니다. 반경 검색은 `MBRContains`로 범위를 먼저 좁힌 다음 거리로 거르세요.

## 제가 정한 설계 가정

기획서에 없어서 제가 정한 것들입니다. 바꾸셔도 테이블 구조는 거의 그대로입니다.

1. **방장 노쇼는 별도 유형(HOST_NO_SHOW)으로 기록합니다.** 제재 횟수에는 참가자 노쇼와 똑같이 셉니다.

## 남은 미정 사항이 걸리는 곳

탈퇴 회원 기록 처리와 과도한 생성·취소 기준은 v1.13에서 결정되어 위 규칙 표에 반영했습니다. 2026-12-20에 정한 아래 두 규칙은 스키마 설계가 아직 없습니다 (자세한 내용은 `docs/backlog.md`).

| 규칙 | 필요한 스키마 | 설계할 때 |
|---|---|---|
| 위치 체크인: 방장 무응답이면 출석, 거부하면 `APPEALING`(제재 보류) | `participation`에 체크인 방법(QR·위치), 방장 거부 시각·사유 | 출석 체크인 기능 |
| 서비스 장애 일괄 처리: 장애 시간대와 체크인 시간이 겹친 모임의 노쇼 제재 일괄 취소, 기한 없음 | 장애 시간대 테이블(시작·끝, 기록한 운영자, 사유) | 노쇼 판정 기능 |

## 확장 (프로토타입 이후)

| 기능 | 붙이는 방법 |
|---|---|
| 차단 | `member_block(blocker_id, blocked_id)` 추가 |
| 알림 | `notification(member_id, type, meeting_id, read_at)` 추가 |
| 긍정 평가 | `meet_again(meeting_id, from_member_id, to_member_id)` 추가 |
| 보증금 | `meeting.deposit_amount` 컬럼과 `deposit(participation_id, status, refunded_at)`, `payment` 추가. 몰수금 분배는 이의 기한이 끝난 뒤 정산 |
| 주소 입력 | `place.source = 'ADDRESS'` 그대로 사용 |
| 신분증 인증 | `member.verification_level`과 `meeting`의 참가 조건 컬럼 하나 추가 |
| 행동 이벤트 기록 | `activity_log(member_id, event_type, meeting_id, created_at)` 추가 |
