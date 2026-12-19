-- 참가 제한 이력이나 영구 정지가 있으면 그 사유(1년·5년)로만 남기고, 진행 중인 개설 제한은 둘 다 없을 때만 남긴다.
-- 개설 제한(최대 7일)은 1년·5년보다 항상 짧으므로 사유를 덮어쓰지 않게 한다.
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
    ELSEIF v_ci IS NOT NULL AND v_create_restricted_until > p_now THEN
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
