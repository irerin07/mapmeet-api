-- 탈퇴가 진행 중 참가와 제재를 확인하면서 모임·참가·제재 행까지 잠그지 않게 한다 (로드맵 41번).
-- 저장 프로시저의 IF EXISTS(SELECT ...)와 SET x = EXISTS(SELECT ...)는 읽은 행을 공유 잠금으로 잡는다 (MySQL 8.4.8에서 확인,
-- WithdrawMemberConcurrencyTest). 모임을 잠근 뒤 회원 행을 기다리는 요청과 서로 기다려 교착이 났다.
-- 회원 행은 계속 먼저 잠근다. 앞선 신청이 끝난 뒤의 상태를 봐야 하기 때문이다.
-- 잠그지 않는 조회는 트랜잭션에서 처음 읽은 시점의 값을 본다. 반드시 트랜잭션 안에서, 다른 조회보다 먼저 부른다.
-- 앞에서 다른 조회를 했으면 그 뒤에 커밋된 신청을 놓친다.
-- 규칙과 오류는 V18과 같다. 표와 기존 데이터는 바꾸지 않는다.
DROP PROCEDURE IF EXISTS withdraw_member;

DELIMITER $$
-- 탈퇴: 개인정보를 보관 테이블로 옮기고 회원 행은 비운다. 참가·출석·채팅 기록은 그대로 둔다
CREATE PROCEDURE withdraw_member(IN p_member_id BIGINT, IN p_now DATETIME)
BEGIN
    DECLARE v_banned BOOLEAN DEFAULT FALSE;
    DECLARE v_sanctioned BOOLEAN DEFAULT FALSE;
    DECLARE v_ci CHAR(64);
    DECLARE v_create_restricted_until DATETIME;
    DECLARE v_count INT;
    -- 진행 중 참가를 확인하기 전에 잠근다. 신청도 회원 행부터 잠그므로 앞선 신청이 끝난 뒤의 상태를 본다
    SELECT ci_hash, status = 'BANNED', create_restricted_until INTO v_ci, v_banned, v_create_restricted_until
      FROM member WHERE id = p_member_id FOR UPDATE;
    -- IF EXISTS와 SET x = EXISTS는 읽은 행을 잠그므로 쓰지 않는다. SELECT ... INTO는 잠그지 않는다
    SELECT COUNT(*) INTO v_count FROM participation p JOIN meeting m ON m.id = p.meeting_id
     WHERE p.member_id = p_member_id AND p.status IN ('REQUESTED','APPROVED')
       AND m.status IN ('RECRUITING','FULL');
    IF v_count > 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'WITHDRAW_ACTIVE_MEETING';
    END IF;
    SELECT COUNT(*) > 0 INTO v_sanctioned FROM sanction
     WHERE member_id = p_member_id AND type IN ('RESTRICT_7D','RESTRICT_30D') AND revoked_at IS NULL;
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
