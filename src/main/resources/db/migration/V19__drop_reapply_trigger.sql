-- 재신청 제한(방장이 거절한 모임, 같은 모임 취소 3회)을 지키던 트리거를 없앤다 (2026-12-29 결정, 로드맵 44번).
-- 트리거의 조회가 participation 인덱스의 빈 구간을 잠가, 서로 다른 모임에 신청한 다른 회원끼리 교착이 났다.
-- 규칙은 그대로다. 앱이 회원 행을 잠근 뒤 검사한다 (ParticipationApplyService, ApplicationHistory). 표와 기존 데이터는 바꾸지 않는다.
DROP TRIGGER trg_participation_reapply;
