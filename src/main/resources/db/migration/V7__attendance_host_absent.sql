-- 출석 값에 HOST_ABSENT(방장 불참) 추가.
-- 기획 결정(2026-12-19): 체크인 마감까지 방장이 한 번도 체크인(QR 띄우기)하지 않은 모임에서는 QR이 없어 참가자도 체크인할 수 없었으므로,
-- 승인된 참가자(방장 제외)의 출석을 HOST_ABSENT로 기록한다. 참석 횟수에도 노쇼에도 세지 않는다. 방장은 NO_SHOW + HOST_NO_SHOW 제재.
ALTER TABLE participation
    MODIFY COLUMN attendance ENUM('ATTENDED','NO_SHOW','APPEALING','CORRECTED','HOST_ABSENT') NULL
        COMMENT 'NULL = 판정 전. HOST_ABSENT = 방장 불참(방장이 체크인하지 않은 모임의 참가자)';
