-- 탈퇴와 탈퇴 1년 뒤 파기를 Java로 옮겨 두 프로시저를 지운다 (로드맵 16번, 2027-01-02 결정).
-- 규칙이 DB와 앱 코드에 나뉘어 있으면 한쪽만 고치기 쉽다. 이제 탈퇴는 MemberWithdrawer, 파기는 MemberPurgeService가 한다.
-- 운영 코드는 두 프로시저를 부른 적이 없다. 표와 기존 데이터는 바꾸지 않는다.
DROP PROCEDURE IF EXISTS withdraw_member;
DROP PROCEDURE IF EXISTS purge_withdrawn_member;
