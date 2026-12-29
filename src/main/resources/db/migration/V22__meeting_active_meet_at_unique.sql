-- 한 방장은 같은 집합 시각에 진행 중(모집중·마감) 모임을 하나만 가진다는 규칙(2026-12-21 결정)을 DB 제약으로 지킨다 (로드맵 41번).
-- 전에는 방장의 회원 행을 잠그고 조회해 지켰다. 제약이 있으면 모임을 고칠 때 회원 행을 잠글 필요가 없다.
-- 종료·취소된 모임은 NULL이라 겹쳐도 된다. active_meet_at을 앞에 두어, 회원 외래 키가 상태에 따라 값이 바뀌는 이 인덱스를 쓰지 않게 한다
-- (쓰면 모임 상태를 바꿀 때마다 방장의 회원 행이 잠긴다. V20과 같은 까닭).
-- STORED 컬럼을 더하면 표를 다시 만드므로, 모임이 많은 DB에서는 그동안 쓰기가 멈춘다.
-- 이미 겹친 진행 중 모임이 있으면 1062 오류로 멈춘다. 그때는 겹친 모임을 먼저 정리한다.
ALTER TABLE meeting
    ADD COLUMN active_meet_at DATETIME GENERATED ALWAYS AS (IF(status IN ('RECRUITING','FULL'), meet_at, NULL)) STORED
        COMMENT '진행 중일 때만 집합 시간. 방장의 같은 시각 모임을 막는다',
    ADD UNIQUE KEY uk_meeting_active_meet_at (active_meet_at, host_id);
