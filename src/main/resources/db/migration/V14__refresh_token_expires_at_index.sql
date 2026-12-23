-- 만료된 리프레시 토큰을 매일 지운다 (로드맵 5번).
-- 인덱스가 없으면 DELETE가 표 전체를 훑으며 모든 행을 잠가, 그동안 로그인·재발급(토큰 저장)이 기다린다.
-- 근거: MySQL 8.4 Reference Manual 17.7.3 "Locks Set by Different SQL Statements in InnoDB"
ALTER TABLE refresh_token
    ADD KEY idx_refresh_token_expires_at (expires_at);
