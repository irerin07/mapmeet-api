-- 모임 개설 제한 중 탈퇴한 회원의 재가입 제한.
-- 기획 결정(2026-12-19): 개설 제한(7일)은 제재 이력으로 세지 않는다. 다만 탈퇴할 때 개설 제한이 진행 중이면
-- 탈퇴 후 다시 가입해 제한을 피하지 못하도록, 그 제한이 끝날 때까지 같은 CI로 재가입할 수 없다.
ALTER TABLE rejoin_restriction
    MODIFY COLUMN reason ENUM('SANCTIONED','BANNED','CREATE_RESTRICTED') NOT NULL
        COMMENT 'SANCTIONED = 참가 제한 이력(1년), BANNED = 영구 정지(5년), CREATE_RESTRICTED = 탈퇴 때 진행 중인 개설 제한(그 종료 시각까지)';

DROP PROCEDURE IF EXISTS withdraw_member;

DELIMITER $$
-- 탈퇴: 개인정보를 보관 테이블로 옮기고 회원 행은 비운다. 참가·출석·채팅 기록은 그대로 둔다
CREATE PROCEDURE withdraw_member(IN p_member_id BIGINT, IN p_now DATETIME)
BEGIN
    DECLARE v_banned BOOLEAN DEFAULT FALSE;
    DECLARE v_sanctioned BOOLEAN DEFAULT FALSE;
    DECLARE v_ci CHAR(64);
    DECLARE v_create_restricted_until DATETIME;
    IF EXISTS (SELECT 1 FROM participation p JOIN meeting m ON m.id = p.meeting_id
               WHERE p.member_id = p_member_id AND p.status IN ('REQUESTED','APPROVED')
                 AND m.status IN ('RECRUITING','FULL')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'WITHDRAW_ACTIVE_MEETING';
    END IF;
    SELECT ci_hash, status = 'BANNED', create_restricted_until INTO v_ci, v_banned, v_create_restricted_until
      FROM member WHERE id = p_member_id FOR UPDATE;
    SET v_sanctioned = EXISTS (SELECT 1 FROM sanction WHERE member_id = p_member_id
                               AND type IN ('RESTRICT_7D','RESTRICT_30D') AND revoked_at IS NULL);
    IF v_ci IS NOT NULL AND (v_banned OR v_sanctioned) THEN
        INSERT INTO rejoin_restriction (ci_hash, reason, expires_at)
        VALUES (v_ci, IF(v_banned,'BANNED','SANCTIONED'), p_now + INTERVAL IF(v_banned,5,1) YEAR)
        ON DUPLICATE KEY UPDATE reason = VALUES(reason), expires_at = GREATEST(expires_at, VALUES(expires_at));
    END IF;
    IF v_ci IS NOT NULL AND v_create_restricted_until IS NOT NULL THEN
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
END$$
DELIMITER ;
