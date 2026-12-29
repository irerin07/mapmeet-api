-- 참가를 거절·취소할 때 DB가 신청자의 회원 행까지 잠그지 않게 한다 (로드맵 41번).
-- 회원 외래 키가 상태에 따라 값이 바뀌는 인덱스(member_id, active_meeting_id / member_id, status)를 쓰고 있어,
-- 상태만 바꿔도 외래 키를 다시 확인하며 회원 행을 잠갔다. 그래서 두 방장이 서로의 신청을 거절하면 교착이 났다.
-- 외래 키가 값이 바뀌지 않는 member_id 하나짜리 인덱스를 쓰게 한다. 규칙(진행 중 신청은 회원·모임당 1개)과 데이터는 그대로다.
-- 아래 세 문장은 합치지 않는다. 같은 인덱스를 한 문장에서 지우고 다시 만들면 MySQL이 바뀐 것이 없다고 보고 건너뛰어,
-- 외래 키가 여전히 (member_id, status)를 쓴다 (MySQL 8.4.8에서 확인, ParticipationHiddenLockTest가 지킨다).
ALTER TABLE participation
    ADD KEY idx_participation_member_fk (member_id),
    DROP INDEX uk_participation_active,
    ADD UNIQUE KEY uk_participation_active (active_meeting_id, member_id);

ALTER TABLE participation
    DROP INDEX idx_participation_member;

ALTER TABLE participation
    ADD KEY idx_participation_member (member_id, status);
