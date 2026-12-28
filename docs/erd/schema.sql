-- 지도 기반 모임 앱 · 프로토타입 스키마 (MySQL 8.0.16+)
-- 기준: 「지도 기반 모임 앱 1차 기획」 v1.9 (2026-12-17)
-- 시간 컬럼은 모두 KST 기준 DATETIME. 좌표는 SRID 4326 (POINT(위도 경도) 축 순서 주의).

SET NAMES utf8mb4;

-- ---------------------------------------------------------------
-- 회원
-- ---------------------------------------------------------------
CREATE TABLE member (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    email               VARCHAR(255)  NULL      COMMENT '로그인 ID. 탈퇴 시 처리 방식은 미정',
    password_hash       VARCHAR(100)  NULL      COMMENT '탈퇴 시 삭제',
    real_name           VARCHAR(50)   NULL      COMMENT '본인인증 실명. 탈퇴 시 withdrawn_member_archive로 옮기고 비움',
    gender              ENUM('MALE','FEMALE') NULL COMMENT '본인인증 성별. 탈퇴 시 옮기고 비움',
    birth_date          DATE          NULL      COMMENT '본인인증 생년월일, 만 나이 계산용. 탈퇴 시 옮기고 비움',
    ci_hash             CHAR(64)      NULL      COMMENT 'HMAC-SHA256(CI). 활성 회원의 중복 가입 방지. 탈퇴 시 NULL로 비우고 필요하면 rejoin_restriction으로 옮김',
    nickname            VARCHAR(20)   NULL      COMMENT '탈퇴 시 비우고 화면에는 탈퇴한 회원으로 표시',
    profile_image_url   VARCHAR(500)  NULL,
    bio                 VARCHAR(300)  NULL,
    role                ENUM('USER','ADMIN') NOT NULL DEFAULT 'USER',
    verification_level  ENUM('PHONE','ID_CARD') NOT NULL DEFAULT 'PHONE' COMMENT '신분증 인증은 추후',
    status              ENUM('ACTIVE','BANNED','WITHDRAWN') NOT NULL DEFAULT 'ACTIVE' COMMENT 'BANNED = 영구 정지',
    restricted_until    DATETIME      NULL      COMMENT '참가·개설 제한 종료 시각. sanction의 비정규화 캐시',
    create_restricted_until DATETIME  NULL      COMMENT '모임 개설만 막는 제한 종료 시각 (과도한 생성·취소)',
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    withdrawn_at        DATETIME      NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_email (email),
    UNIQUE KEY uk_member_ci_hash (ci_hash),
    UNIQUE KEY uk_member_nickname (nickname),
    CONSTRAINT ck_member_profile CHECK (
        status = 'WITHDRAWN'
        OR (password_hash IS NOT NULL AND real_name IS NOT NULL AND gender IS NOT NULL
            AND birth_date IS NOT NULL AND nickname IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 탈퇴 회원 개인정보 분리 보관 (분쟁 대응, 탈퇴 후 1년. 프로필 사진 포함, 소개·비밀번호는 즉시 삭제). 운영자만 조회. 기간이 지나면 purge_withdrawn_member로 파기
CREATE TABLE withdrawn_member_archive (
    member_id     BIGINT        NOT NULL,
    email         VARCHAR(255)  NULL,
    real_name     VARCHAR(50)   NOT NULL,
    gender        ENUM('MALE','FEMALE') NOT NULL,
    birth_date    DATE          NOT NULL,
    nickname      VARCHAR(20)   NOT NULL,
    profile_image_url VARCHAR(500) NULL COMMENT '이미지 파일도 1년 보관. 파기 배치가 저장소 파일까지 지운다',
    withdrawn_at  DATETIME      NOT NULL,
    purge_at      DATETIME      NOT NULL COMMENT 'withdrawn_at + 1년',
    PRIMARY KEY (member_id),
    KEY idx_archive_purge (purge_at),
    CONSTRAINT fk_archive_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 탈퇴 후 재가입 제한 (제재 이력 1년, 영구 정지 5년, 탈퇴 때 진행 중인 개설 제한은 그 종료 시각까지. Flyway V4~V6). 기간이 지나면 배치로 삭제
CREATE TABLE rejoin_restriction (
    id          BIGINT    NOT NULL AUTO_INCREMENT,
    ci_hash     CHAR(64)  NOT NULL,
    reason      ENUM('SANCTIONED','BANNED','CREATE_RESTRICTED') NOT NULL,
    expires_at  DATETIME  NOT NULL,
    created_at  DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_rejoin_ci_hash (ci_hash),
    KEY idx_rejoin_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- JWT 리프레시 토큰 (원문 대신 해시 저장). family_id·used_at은 Flyway V3: 회전 + 재사용 감지
CREATE TABLE refresh_token (
    id          BIGINT    NOT NULL AUTO_INCREMENT,
    member_id   BIGINT    NOT NULL,
    token_hash  CHAR(64)  NOT NULL,
    family_id   CHAR(36)  NOT NULL COMMENT '로그인 한 번에서 이어지는 토큰 묶음 (UUID)',
    expires_at  DATETIME  NOT NULL,
    used_at     DATETIME  NULL     COMMENT '재발급에 쓴 시각. NULL이면 아직 쓰지 않은 토큰',
    created_at  DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_refresh_token_hash (token_hash),
    KEY idx_refresh_member (member_id),
    KEY idx_refresh_token_family_id (family_id),
    KEY idx_refresh_token_expires_at (expires_at),
    CONSTRAINT fk_refresh_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 가입 동의 기록 (Flyway V2). 동의한 항목마다 한 행
CREATE TABLE member_agreement (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    member_id   BIGINT       NOT NULL,
    type        ENUM('TERMS_OF_SERVICE','PRIVACY_COLLECTION','CI_RETENTION','LOCATION_SERVICE','MARKETING') NOT NULL COMMENT '동의 항목. MARKETING만 선택',
    version     VARCHAR(20)  NOT NULL COMMENT '동의한 약관 버전',
    agreed_at   DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_agreement (member_id, type, version),
    CONSTRAINT fk_member_agreement_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------
-- 장소 · 카테고리
-- ---------------------------------------------------------------
CREATE TABLE category (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    parent_id   BIGINT       NULL     COMMENT '하위 카테고리 확장용 (운동 → 러닝)',
    code        VARCHAR(30)  NOT NULL COMMENT 'FOOD, SPORTS, TALK, ETC',
    name        VARCHAR(30)  NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (code),
    CONSTRAINT fk_category_parent FOREIGN KEY (parent_id) REFERENCES category (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE place (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    source          ENUM('SANGGA','PARK','STATION','MUSEUM','TOUR','ADDRESS') NOT NULL COMMENT 'ADDRESS = 주소 입력 (프로토타입 제외)',
    source_id       VARCHAR(50)   NOT NULL COMMENT '원본 레코드 ID (상가업소번호 등). 같은 장소 묶기의 기준',
    name            VARCHAR(200)  NOT NULL,
    industry_code   VARCHAR(20)   NULL     COMMENT '상가정보 업종 소분류 코드',
    industry_name   VARCHAR(100)  NULL,
    road_address    VARCHAR(300)  NULL,
    jibun_address   VARCHAR(300)  NULL,
    district_code   CHAR(5)       NULL     COMMENT '시군구 코드. 지도 시군구 묶음·비회원 지역별 모임 수 집계용 (V11에서 sigungu_code에서 이름 변경)',
    location        POINT         NOT NULL SRID 4326,
    data_version    VARCHAR(20)   NOT NULL COMMENT '적재 기준 (예: 202609)',
    active          BOOLEAN       NOT NULL DEFAULT TRUE COMMENT '재적재 때 원본에서 사라지면 FALSE. 모임이 참조하므로 삭제하지 않음',
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_place_source (source, source_id),
    SPATIAL KEY sidx_place_location (location),
    FULLTEXT KEY ftx_place_name (name) WITH PARSER ngram,
    KEY idx_place_district (district_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------
-- 모임 · 참가
-- ---------------------------------------------------------------
CREATE TABLE meeting (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    host_id             BIGINT        NOT NULL,
    place_id            BIGINT        NOT NULL,
    category_id         BIGINT        NOT NULL,
    title               VARCHAR(100)  NOT NULL,
    description         TEXT          NOT NULL,
    meet_at             DATETIME      NOT NULL COMMENT '집합 시간',
    capacity            SMALLINT UNSIGNED NULL COMMENT '방장 포함. NULL = 제한 없음',
    approved_count      SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '승인 인원(방장 포함). 조건부 UPDATE로 정원 동시성 제어',
    join_type           ENUM('APPROVAL','INSTANT') NOT NULL DEFAULT 'APPROVAL',
    gender_condition    ENUM('ANY','MALE','FEMALE') NOT NULL DEFAULT 'ANY',
    age_bands           SET('20S','30S','40S','50_PLUS') NULL COMMENT 'NULL = 연령 무관. 만 나이 기준',
    cancel_deadline_at  DATETIME      NOT NULL COMMENT '참가 취소 기한 = 신청 마감 (집합 N시간 전)',
    checkin_start_at    DATETIME      NOT NULL COMMENT '집합 시간 기준 10분 단위',
    checkin_end_at      DATETIME      NOT NULL COMMENT '이 시각에 노쇼 판정',
    status              ENUM('RECRUITING','FULL','ENDED','CANCELED') NOT NULL DEFAULT 'RECRUITING',
    attendance_judged_at DATETIME     NULL     COMMENT '노쇼 판정 배치 완료 시각 (중복 실행 방지)',
    kakao_map_url       VARCHAR(500)  NULL     COMMENT '방장이 붙여 넣은 카카오맵 링크',
    create_request_key  VARCHAR(36)   NULL     COMMENT '개설 요청 멱등키(UUID). 같은 키 재요청은 이 모임을 돌려준다',
    ended_at            DATETIME      NULL,
    canceled_at         DATETIME      NULL,
    cancel_type         ENUM('NO_PARTICIPANTS','AGREED','ADMIN') NULL
                        COMMENT 'NO_PARTICIPANTS = 참가자 없이 방장 취소, AGREED = 과반수 동의 취소, ADMIN = 운영자 취소',
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_meeting_host_status (host_id, status),
    KEY idx_meeting_place_status (place_id, status, meet_at),
    KEY idx_meeting_status_meet (status, meet_at),
    KEY idx_meeting_checkin_end (status, checkin_end_at),
    KEY idx_meeting_deadline (status, cancel_deadline_at),
    KEY idx_meeting_host_cancel (host_id, cancel_type, canceled_at),
    UNIQUE KEY uk_meeting_host_create_request_key (host_id, create_request_key),
    CONSTRAINT fk_meeting_host FOREIGN KEY (host_id) REFERENCES member (id),
    CONSTRAINT fk_meeting_place FOREIGN KEY (place_id) REFERENCES place (id),
    CONSTRAINT fk_meeting_category FOREIGN KEY (category_id) REFERENCES category (id),
    CONSTRAINT ck_meeting_capacity CHECK (capacity IS NULL OR (capacity BETWEEN 2 AND 999 AND approved_count <= capacity)),
    CONSTRAINT ck_meeting_times CHECK (cancel_deadline_at <= meet_at AND checkin_start_at < checkin_end_at),
    CONSTRAINT ck_meeting_cancel CHECK ((status = 'CANCELED') = (cancel_type IS NOT NULL AND canceled_at IS NOT NULL)),
    CONSTRAINT ck_meeting_checkin_window CHECK (
        checkin_start_at <= meet_at AND checkin_end_at >= meet_at
        AND TIMESTAMPDIFF(SECOND, checkin_start_at, meet_at) % 600 = 0
        AND TIMESTAMPDIFF(SECOND, meet_at, checkin_end_at) % 600 = 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 신청 1번 = 1행. 거절·취소 뒤 다시 신청하면 새 행을 만들어 이력을 남긴다 (스팸 판단, 이의 검토용)
-- 방장도 role=HOST 행으로 들어간다 (정원 포함, 방장 체크인 기록)
CREATE TABLE participation (
    id                  BIGINT    NOT NULL AUTO_INCREMENT,
    meeting_id          BIGINT    NOT NULL,
    member_id           BIGINT    NOT NULL,
    role                ENUM('HOST','PARTICIPANT') NOT NULL DEFAULT 'PARTICIPANT',
    status              ENUM('REQUESTED','APPROVED','REJECTED','CANCELED') NOT NULL,
    auto_rejected       BOOLEAN   NOT NULL DEFAULT FALSE COMMENT '신청 마감 시 승인 대기 자동 거절',
    late_cancel         BOOLEAN   NOT NULL DEFAULT FALSE COMMENT '취소 기한 후 취소',
    attendance          ENUM('ATTENDED','NO_SHOW','APPEALING','CORRECTED','HOST_ABSENT') NULL COMMENT 'NULL = 판정 전. HOST_ABSENT = 방장 불참(방장이 체크인하지 않은 모임의 참가자, Flyway V7)',
    checked_in_at       DATETIME  NULL,
    checkin_distance_m  SMALLINT UNSIGNED NULL COMMENT '체크인 시 장소까지 거리. 좌표 원본은 저장하지 않음',
    requested_at        DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_at          DATETIME  NULL,
    canceled_at         DATETIME  NULL,
    host_meeting_id     BIGINT GENERATED ALWAYS AS (IF(role = 'HOST', meeting_id, NULL)) STORED
                        COMMENT '모임당 방장 행은 1개',
    active_meeting_id   BIGINT GENERATED ALWAYS AS (IF(status IN ('REQUESTED','APPROVED'), meeting_id, NULL)) STORED
                        COMMENT '한 모임에 진행 중(신청·승인) 기록은 회원당 1개',
    PRIMARY KEY (id),
    UNIQUE KEY uk_participation_active (member_id, active_meeting_id),
    KEY idx_participation_history (meeting_id, member_id, requested_at),
    UNIQUE KEY uk_participation_host (host_meeting_id),
    KEY idx_participation_member (member_id, status),
    KEY idx_participation_meeting (meeting_id, status),
    KEY idx_participation_status_meeting (status, meeting_id),
    CONSTRAINT fk_participation_meeting FOREIGN KEY (meeting_id) REFERENCES meeting (id),
    CONSTRAINT fk_participation_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT ck_participation_host CHECK (role = 'PARTICIPANT' OR status IN ('APPROVED','CANCELED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 재신청 제한: 방장이 거절한 모임에는 다시 신청할 수 없고(신청 마감 때 자동 거절된 것은 막지 않음, Flyway V17), 같은 모임 취소는 3회까지 (3회 취소 뒤에는 재신청 불가)
-- 애플리케이션도 같은 검사를 해서 사용자에게 알맞은 안내를 보여 준다. 트리거는 마지막 안전장치
DELIMITER //
CREATE TRIGGER trg_participation_reapply BEFORE INSERT ON participation
FOR EACH ROW
BEGIN
    IF NEW.role = 'PARTICIPANT' THEN
        IF EXISTS (SELECT 1 FROM participation
                   WHERE meeting_id = NEW.meeting_id AND member_id = NEW.member_id
                     AND status = 'REJECTED' AND auto_rejected = FALSE) THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'REAPPLY_REJECTED';
        END IF;
        IF (SELECT COUNT(*) FROM participation
            WHERE meeting_id = NEW.meeting_id AND member_id = NEW.member_id AND status = 'CANCELED') >= 3 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'REAPPLY_CANCEL_LIMIT';
        END IF;
    END IF;
END//
DELIMITER ;

-- 참가자가 있는 모임의 방장 취소 요청 (과반수 동의, 2시간 무응답 = 동의)
CREATE TABLE cancel_request (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    meeting_id      BIGINT        NOT NULL,
    reason          VARCHAR(500)  NOT NULL,
    eligible_count  TINYINT UNSIGNED NOT NULL COMMENT '요청 시점의 승인 참가자 수 (방장 제외)',
    status          ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
    requested_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at      DATETIME      NOT NULL COMMENT 'requested_at + 2시간',
    resolved_at     DATETIME      NULL,
    pending_meeting_id BIGINT GENERATED ALWAYS AS (IF(status = 'PENDING', meeting_id, NULL)) STORED
                       COMMENT '모임당 진행 중인 취소 요청은 1개',
    PRIMARY KEY (id),
    UNIQUE KEY uk_cancel_request_pending (pending_meeting_id),
    KEY idx_cancel_request_meeting (meeting_id, status),
    KEY idx_cancel_request_expires (status, expires_at),
    CONSTRAINT fk_cancel_request_meeting FOREIGN KEY (meeting_id) REFERENCES meeting (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE cancel_vote (
    id                  BIGINT    NOT NULL AUTO_INCREMENT,
    cancel_request_id   BIGINT    NOT NULL,
    member_id           BIGINT    NOT NULL,
    agree               BOOLEAN   NOT NULL,
    voted_at            DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cancel_vote (cancel_request_id, member_id),
    CONSTRAINT fk_cancel_vote_request FOREIGN KEY (cancel_request_id) REFERENCES cancel_request (id),
    CONSTRAINT fk_cancel_vote_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------
-- 채팅
-- ---------------------------------------------------------------
CREATE TABLE chat_message (
    id          BIGINT         NOT NULL AUTO_INCREMENT,
    meeting_id  BIGINT         NOT NULL COMMENT '모임 1개 = 채팅방 1개',
    sender_id   BIGINT         NOT NULL,
    content     VARCHAR(1000)  NOT NULL,
    hidden_at   DATETIME       NULL     COMMENT '신고 처리로 가린 시각',
    created_at  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_chat_meeting (meeting_id, id),
    CONSTRAINT fk_chat_meeting FOREIGN KEY (meeting_id) REFERENCES meeting (id),
    CONSTRAINT fk_chat_sender FOREIGN KEY (sender_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------
-- 제재
-- ---------------------------------------------------------------
-- 위반 원장: 노쇼·방장 노쇼·늦은 취소·취소 이의 인정(HOST_CANCEL, 노쇼 1회로 환산). 이의가 받아들여지면 revoked_at 기록
CREATE TABLE penalty_event (
    id                  BIGINT    NOT NULL AUTO_INCREMENT,
    member_id           BIGINT    NOT NULL,
    type                ENUM('NO_SHOW','HOST_NO_SHOW','LATE_CANCEL','HOST_CANCEL') NOT NULL
                        COMMENT 'HOST_CANCEL은 방장 참가 행에 기록하므로 한 모임에서 이의가 여러 건 인정돼도 1회',
    participation_id    BIGINT    NOT NULL,
    occurred_at         DATETIME  NOT NULL,
    revoked_at          DATETIME  NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_penalty_participation (participation_id, type),
    KEY idx_penalty_member_time (member_id, occurred_at),
    CONSTRAINT fk_penalty_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_penalty_participation FOREIGN KEY (participation_id) REFERENCES participation (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 실제로 내려진 제재. 최근 90일 노쇼 환산 횟수(노쇼 + 방장 노쇼 + 취소 이의 인정 + 늦은 취소 3회당 1)로 단계 결정
-- CREATE_RESTRICT_7D는 과도한 생성·취소에 대한 개설 제한으로, 단계 제재와 따로 센다
CREATE TABLE sanction (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    member_id           BIGINT        NOT NULL,
    type                ENUM('WARNING','RESTRICT_7D','RESTRICT_30D','BAN','CREATE_RESTRICT_7D') NOT NULL,
    penalty_event_id    BIGINT        NULL     COMMENT '단계 제재를 촉발한 위반. 영구 정지는 NULL',
    report_id           BIGINT        NULL     COMMENT '영구 정지 근거 신고',
    starts_at           DATETIME      NOT NULL,
    ends_at             DATETIME      NULL     COMMENT 'WARNING·BAN은 NULL',
    revoked_at          DATETIME      NULL     COMMENT '이의 제기로 취소',
    issued_by           BIGINT        NULL     COMMENT '운영자가 내린 경우',
    reason              VARCHAR(500)  NULL,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_sanction_member (member_id, type, revoked_at),
    CONSTRAINT fk_sanction_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_sanction_penalty FOREIGN KEY (penalty_event_id) REFERENCES penalty_event (id),
    CONSTRAINT fk_sanction_issuer FOREIGN KEY (issued_by) REFERENCES member (id),
    CONSTRAINT ck_sanction_period CHECK (
        (type IN ('RESTRICT_7D','RESTRICT_30D','CREATE_RESTRICT_7D') AND ends_at IS NOT NULL AND ends_at > starts_at)
        OR (type IN ('WARNING','BAN') AND ends_at IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------
-- 신고 · 이의 제기
-- ---------------------------------------------------------------
CREATE TABLE report (
    id                      BIGINT        NOT NULL AUTO_INCREMENT,
    reporter_id             BIGINT        NOT NULL,
    type                    ENUM('GENERAL','ATTENDANCE_APPEAL','CANCEL_APPEAL') NOT NULL,
    target_member_id        BIGINT        NULL,
    target_meeting_id       BIGINT        NULL,
    target_message_id       BIGINT        NULL,
    target_participation_id BIGINT        NULL COMMENT '출석 이의 대상',
    reason_code             ENUM('SPAM','HARASSMENT','SOLICITATION','FALSE_PURPOSE','OTHER') NULL COMMENT '일반 신고 사유',
    content                 TEXT          NOT NULL,
    status                  ENUM('RECEIVED','IN_REVIEW','RESOLVED') NOT NULL DEFAULT 'RECEIVED',
    result                  ENUM('ACTION_TAKEN','DISMISSED','ATTENDANCE_CORRECTED','NO_SHOW_UPHELD') NULL,
    result_note             VARCHAR(500)  NULL COMMENT '신고자에게 보이는 처리 결과',
    handled_by              BIGINT        NULL,
    created_at              DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at             DATETIME      NULL,
    appeal_participation_id BIGINT GENERATED ALWAYS AS (IF(type = 'ATTENDANCE_APPEAL', target_participation_id, NULL)) STORED
                            COMMENT '참가 1건당 출석 이의는 1번',
    cancel_appeal_key       VARCHAR(41) GENERATED ALWAYS AS (IF(type = 'CANCEL_APPEAL', CONCAT(reporter_id, ':', target_meeting_id), NULL)) STORED
                            COMMENT '모임 취소 이의는 참가자당 1번',
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_attendance_appeal (appeal_participation_id),
    UNIQUE KEY uk_report_cancel_appeal (cancel_appeal_key),
    KEY idx_report_status (status, created_at),
    KEY idx_report_reporter (reporter_id),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES member (id),
    CONSTRAINT fk_report_target_member FOREIGN KEY (target_member_id) REFERENCES member (id),
    CONSTRAINT fk_report_target_meeting FOREIGN KEY (target_meeting_id) REFERENCES meeting (id),
    CONSTRAINT fk_report_target_message FOREIGN KEY (target_message_id) REFERENCES chat_message (id),
    CONSTRAINT fk_report_target_participation FOREIGN KEY (target_participation_id) REFERENCES participation (id),
    CONSTRAINT fk_report_handler FOREIGN KEY (handled_by) REFERENCES member (id),
    CONSTRAINT ck_report_one_target CHECK (
        (target_member_id IS NOT NULL) + (target_meeting_id IS NOT NULL)
      + (target_message_id IS NOT NULL) + (target_participation_id IS NOT NULL) = 1
    ),
    CONSTRAINT ck_report_type_target CHECK (
        (type = 'ATTENDANCE_APPEAL' AND target_participation_id IS NOT NULL)
        OR (type = 'CANCEL_APPEAL' AND target_meeting_id IS NOT NULL)
        OR (type = 'GENERAL' AND target_participation_id IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE sanction
    ADD CONSTRAINT fk_sanction_report FOREIGN KEY (report_id) REFERENCES report (id);

-- ---------------------------------------------------------------
-- 탈퇴와 기록 파기
-- ---------------------------------------------------------------
DELIMITER //
-- 탈퇴: 개인정보를 보관 테이블로 옮기고 회원 행은 비운다. 참가·출석·채팅 기록은 그대로 둔다
CREATE PROCEDURE withdraw_member(IN p_member_id BIGINT, IN p_now DATETIME)
BEGIN
    DECLARE v_banned BOOLEAN DEFAULT FALSE;
    DECLARE v_sanctioned BOOLEAN DEFAULT FALSE;
    DECLARE v_ci CHAR(64);
    DECLARE v_create_restricted_until DATETIME;
    -- 진행 중 참가를 확인하기 전에 잠근다. 신청도 회원 행부터 잠그므로 앞선 신청이 끝난 뒤의 상태를 본다
    SELECT ci_hash, status = 'BANNED', create_restricted_until INTO v_ci, v_banned, v_create_restricted_until
      FROM member WHERE id = p_member_id FOR UPDATE;
    IF EXISTS (SELECT 1 FROM participation p JOIN meeting m ON m.id = p.meeting_id
               WHERE p.member_id = p_member_id AND p.status IN ('REQUESTED','APPROVED')
                 AND m.status IN ('RECRUITING','FULL')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'WITHDRAW_ACTIVE_MEETING';
    END IF;
    SET v_sanctioned = EXISTS (SELECT 1 FROM sanction WHERE member_id = p_member_id
                               AND type IN ('RESTRICT_7D','RESTRICT_30D') AND revoked_at IS NULL);
    IF v_ci IS NOT NULL AND (v_banned OR v_sanctioned) THEN
        INSERT INTO rejoin_restriction (ci_hash, reason, expires_at)
        VALUES (v_ci, IF(v_banned,'BANNED','SANCTIONED'), p_now + INTERVAL IF(v_banned,5,1) YEAR)
        ON DUPLICATE KEY UPDATE reason = VALUES(reason), expires_at = GREATEST(expires_at, VALUES(expires_at));
    ELSEIF v_ci IS NOT NULL AND v_create_restricted_until > p_now THEN
        -- 개설 제한은 제재 이력이 아니지만, 탈퇴로 피하지 못하게 진행 중이면 그 종료 시각까지 막는다
        INSERT INTO rejoin_restriction (ci_hash, reason, expires_at)
        VALUES (v_ci, 'CREATE_RESTRICTED', v_create_restricted_until)
        ON DUPLICATE KEY UPDATE reason = VALUES(reason), expires_at = GREATEST(expires_at, VALUES(expires_at));
    END IF;
    INSERT INTO withdrawn_member_archive (member_id, email, real_name, gender, birth_date, nickname, profile_image_url, withdrawn_at, purge_at)
    SELECT id, email, real_name, gender, birth_date, nickname, profile_image_url, p_now, p_now + INTERVAL 1 YEAR FROM member WHERE id = p_member_id;
    UPDATE member SET email = NULL, password_hash = NULL, real_name = NULL, gender = NULL, birth_date = NULL,
           ci_hash = NULL, nickname = NULL, profile_image_url = NULL, bio = NULL,
           status = 'WITHDRAWN', withdrawn_at = p_now
     WHERE id = p_member_id;
    DELETE FROM refresh_token WHERE member_id = p_member_id;
END//

-- 탈퇴 1년 뒤 파기 (배치가 purge_at이 지난 회원마다 호출). 처리 중인 신고는 남기고, 끝나면 다음 실행 때 지운다
CREATE PROCEDURE purge_withdrawn_member(IN p_member_id BIGINT)
BEGIN
    CREATE TEMPORARY TABLE IF NOT EXISTS tmp_purge_report (id BIGINT PRIMARY KEY);
    DELETE FROM tmp_purge_report;
    INSERT INTO tmp_purge_report
    SELECT r.id FROM report r
     WHERE r.status = 'RESOLVED'
       AND (r.reporter_id = p_member_id OR r.target_member_id = p_member_id
            OR r.target_message_id IN (SELECT id FROM chat_message WHERE sender_id = p_member_id)
            OR r.target_participation_id IN (SELECT id FROM participation WHERE member_id = p_member_id));
    UPDATE sanction SET report_id = NULL WHERE report_id IN (SELECT id FROM tmp_purge_report);
    DELETE FROM sanction WHERE member_id = p_member_id;
    DELETE FROM penalty_event WHERE member_id = p_member_id;
    DELETE FROM report WHERE id IN (SELECT id FROM tmp_purge_report);
    DELETE FROM withdrawn_member_archive WHERE member_id = p_member_id;
    DROP TEMPORARY TABLE tmp_purge_report;
END//
DELIMITER ;

-- ---------------------------------------------------------------
-- 초기 데이터
-- ---------------------------------------------------------------
INSERT INTO category (code, name, sort_order) VALUES
    ('FOOD',   '맛집', 1),
    ('SPORTS', '운동', 2),
    ('TALK',   '대화', 3),
    ('ETC',    '기타', 4);

-- 주기 작업 잠금 (Flyway V15, ShedLock). 시각은 다른 표와 달리 UTC다. 행을 직접 지우지 않는다
CREATE TABLE shedlock (
    name       VARCHAR(64)  NOT NULL COMMENT '작업 이름',
    lock_until DATETIME(3)  NOT NULL COMMENT '이 시각(UTC)까지 다른 서버가 실행하지 못한다',
    locked_at  DATETIME(3)  NOT NULL COMMENT '잠금을 얻은 시각(UTC)',
    locked_by  VARCHAR(255) NOT NULL COMMENT '잠금을 얻은 서버 이름',
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 시군구 표 (Flyway V10에서 sigungu로 만들고 V11에서 district로 이름 변경). 데이터는 V10__sigungu.sql(269행)에서 V12가 구가 있는 시 13행을 뺀 256행 (법정동코드 전체자료의 현존 시군구)
CREATE TABLE district (
    code       CHAR(5)      NOT NULL COMMENT '법정동코드 앞 5자리',
    province_name VARCHAR(20)  NOT NULL COMMENT '시도 이름 (예: 서울특별시)',
    name       VARCHAR(50)  NOT NULL COMMENT '시도를 뺀 시군구 이름 (예: 종로구, 수원시 장안구). 세종은 세종특별자치시',
    latitude   DOUBLE       NULL     COMMENT '대표 위치 위도 (V13, 경계 안의 점, 없으면 묶음 조회가 장소 평균을 쓴다)',
    longitude  DOUBLE       NULL     COMMENT '대표 위치 경도 (V13)',
    PRIMARY KEY (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 시도 표 (Flyway V16). 데이터는 V16__province.sql의 16행. district와는 코드 앞 2자리로 잇는다
CREATE TABLE province (
    code       CHAR(2)     NOT NULL COMMENT '시군구 코드 앞 2자리',
    name       VARCHAR(20) NOT NULL COMMENT '시도 이름 (예: 서울특별시). district.province_name과 같다',
    short_name VARCHAR(10) NOT NULL COMMENT '지도 이름표에 쓰는 짧은 이름 (예: 서울)',
    latitude   DOUBLE      NOT NULL COMMENT '대표 위치 위도',
    longitude  DOUBLE      NOT NULL COMMENT '대표 위치 경도',
    PRIMARY KEY (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
