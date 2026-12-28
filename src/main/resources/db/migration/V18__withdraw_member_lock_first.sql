-- 탈퇴는 회원 행부터 잠근 뒤 진행 중 참가를 확인한다 (로드맵 40번).
-- V6까지는 확인을 먼저 해서, 신청이 회원 행을 잠그고 참가 행을 넣기 전에 탈퇴가 끼어들면
--   - 트랜잭션 안에서 부르면 교착이 나고
--   - 트랜잭션 없이 부르면 탈퇴한 회원의 승인 대기 신청이 남았다 (둘 다 WithdrawMemberConcurrencyTest의 순서로 재현, 2026-12-29)
-- 잠금은 트랜잭션이 끝날 때 풀린다. 반드시 트랜잭션 안에서 부른다. 밖에서 부르면 문장마다 커밋되어 확인과 탈퇴 사이에 신청이 들어올 수 있다.
-- 순서 말고는 V6과 같다. 표와 기존 데이터는 바꾸지 않는다.
DROP PROCEDURE IF EXISTS withdraw_member;

DELIMITER $$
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
