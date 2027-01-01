-- 취소 요청의 대상 인원을 정원(방장 포함 999명)에 맞게 넓힌다.
-- V8이 정원과 승인 인원을 SMALLINT UNSIGNED로 넓히면서 이 칸을 빠뜨렸다. 참가자가 256명 이상인 모임은 취소를 요청할 수 없었다.
-- 인원을 담는 다른 칸은 meeting.capacity와 meeting.approved_count뿐이고 둘 다 V8에서 넓혔다.
ALTER TABLE cancel_request
    MODIFY COLUMN eligible_count SMALLINT UNSIGNED NOT NULL COMMENT '요청 시점의 승인 참가자 수 (방장 제외)';
