-- 모임 개설 요청의 멱등키를 저장한다.
-- 기획 결정(2026-12-21): 버튼 연타·네트워크 재전송으로 같은 모임이 두 번 생기지 않게 서버에서도 막는다.
-- 화면이 개설 화면마다 고유 키(UUID)를 만들어 보내고, 같은 키로 다시 온 요청은 새로 만들지 않고 처음 만든 모임을 돌려준다.
-- 서비스는 방장 회원 행을 잠근 뒤 키를 찾으므로 동시 요청도 한 줄로 처리되고, 유니크 제약이 마지막 안전장치다.
-- 기존 모임과 키 없이 만든 모임은 NULL이며, NULL은 유니크 검사에서 서로 겹치지 않는다.
ALTER TABLE meeting
    ADD COLUMN create_request_key VARCHAR(36) NULL AFTER kakao_map_url,
    ADD CONSTRAINT uk_meeting_host_create_request_key UNIQUE (host_id, create_request_key);
