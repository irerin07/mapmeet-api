-- 리프레시 토큰 회전 + 재사용 감지.
-- 재발급할 때마다 새 토큰을 주고 옛 토큰은 지우지 않고 used_at을 남긴다. 이미 쓴 토큰(used_at이 있는 토큰)이 다시 오면
-- 탈취로 보고 같은 로그인 묶음(family_id)의 토큰을 모두 지운다. 로그아웃도 묶음 단위로 지우므로 다른 기기 로그인은 남는다.
-- 기존 행이 있어도 통과하도록 NULL로 추가하고, 행마다 별도 묶음으로 채운 뒤 NOT NULL로 바꾼다.
ALTER TABLE refresh_token
    ADD COLUMN family_id CHAR(36) NULL COMMENT '로그인 한 번에서 이어지는 토큰 묶음 (UUID)' AFTER token_hash,
    ADD COLUMN used_at DATETIME NULL COMMENT '재발급에 쓴 시각. NULL이면 아직 쓰지 않은 토큰' AFTER expires_at;

UPDATE refresh_token SET family_id = UUID() WHERE family_id IS NULL;

ALTER TABLE refresh_token
    MODIFY COLUMN family_id CHAR(36) NOT NULL COMMENT '로그인 한 번에서 이어지는 토큰 묶음 (UUID)',
    ADD KEY idx_refresh_token_family_id (family_id);
