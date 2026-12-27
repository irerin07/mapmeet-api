-- 신청 마감 때 자동 거절된 회원은, 방장이 일정을 미뤄 신청이 다시 열리면 재신청할 수 있다 (2026-12-27 결정, 로드맵 13번).
-- 재신청을 막는 것은 방장이 거절한 경우뿐이다. 취소 3회 제한은 그대로다.
DROP TRIGGER trg_participation_reapply;

DELIMITER $$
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
END$$
DELIMITER ;

-- 자동 거절 작업이 1분마다 승인 대기 신청을 찾는다. status로 시작하는 인덱스가 없으면 매번 참가 표 전체를 훑는다.
ALTER TABLE participation
    ADD KEY idx_participation_status_meeting (status, meeting_id);
