-- 정원 범위를 2~999명 또는 제한 없음으로 넓힌다.
-- 기획 결정(2026-12-20, 기획서 v1.17): 방장이 정원을 방장 포함 2~999명 중에서 고르거나 '제한 없음'을 고른다.
-- 제한 없음은 capacity = NULL로 저장하고, 그런 모임은 정원이 차지 않으므로 마감(FULL)이 되지 않는다.
-- TINYINT UNSIGNED(최대 255)로는 999를 담을 수 없어 승인 인원과 함께 SMALLINT UNSIGNED로 넓힌다.
-- CHECK가 참조하는 컬럼은 바꿀 수 없으므로 제약을 먼저 지우고 다시 만든다.
ALTER TABLE meeting DROP CHECK ck_meeting_capacity;

ALTER TABLE meeting
    MODIFY COLUMN capacity SMALLINT UNSIGNED NULL COMMENT '방장 포함. NULL = 제한 없음',
    MODIFY COLUMN approved_count SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '승인 인원(방장 포함). 조건부 UPDATE로 정원 동시성 제어';

ALTER TABLE meeting
    ADD CONSTRAINT ck_meeting_capacity CHECK (
        capacity IS NULL OR (capacity BETWEEN 2 AND 999 AND approved_count <= capacity)
    );
