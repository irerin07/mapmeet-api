import subprocess, sys
def q(sql):
    r = subprocess.run(['docker','exec','-i','erd-verify','mysql','-uroot','-pverify','--default-character-set=utf8mb4','-N','-B','meetup'],
                       input=sql.encode('utf-8'), capture_output=True)
    err = '\n'.join(l for l in r.stderr.decode('utf-8','replace').splitlines() if 'Using a password' not in l)
    return r.returncode == 0, r.stdout.decode('utf-8','replace').strip(), err.strip()
T = []
SCHEMA = sys.argv[1]
def t(name, sql, expect='ok', want=None): T.append((name, sql, expect, want))

M = "INSERT INTO member (email,password_hash,real_name,gender,birth_date,ci_hash,nickname{x}) VALUES "
t('회원 5명 생성', M.format(x=',role') + ",".join(
    f"('u{i}@t.dev','h','이름{i}','{'MALE' if i%2 else 'FEMALE'}','1995-0{i}-01',REPEAT('{i}',64),'닉{i}','{'ADMIN' if i==5 else 'USER'}')" for i in range(1,6)))
t('CI 중복 가입 차단', M.format(x='') + "('x@t.dev','h','중복','MALE','1990-01-01',REPEAT('1',64),'닉x')", 'fail')
t('탈퇴 회원 CI NULL 여러 명 허용', M.format(x='') + "(NULL,'h','탈퇴1','MALE','1990-01-01',NULL,'탈퇴1'),(NULL,'h','탈퇴2','MALE','1990-01-01',NULL,'탈퇴2')")
P = "INSERT INTO place (source,source_id,name,district_code,location,data_version) VALUES "
t('장소 적재 (위도 경도 순서)', P + "('SANGGA','S1','스타벅스 시청점','11140',ST_GeomFromText('POINT(37.5665 126.9780)',4326),'202609'),('PARK','P1','서울숲공원','11200',ST_GeomFromText('POINT(37.5444 127.0374)',4326),'202609')")
t('경도 위도 순서로 넣으면 거부', P + "('SANGGA','S2','잘못된 좌표',NULL,ST_GeomFromText('POINT(126.9780 37.5665)',4326),'202609')", 'fail')
t('같은 원본 레코드 중복 차단', P + "('SANGGA','S1','중복',NULL,ST_GeomFromText('POINT(37.5 127.0)',4326),'202609')", 'fail')
t('반경 3km 장소 검색', "SELECT name FROM place WHERE ST_Distance_Sphere(location, ST_GeomFromText('POINT(37.5700 126.9800)',4326)) <= 3000", want='스타벅스 시청점')
t('장소명 ngram 검색', "SELECT name FROM place WHERE MATCH(name) AGAINST('시청' IN BOOLEAN MODE)", want='스타벅스 시청점')

MT = "INSERT INTO meeting (host_id,place_id,category_id,title,description,meet_at,capacity,join_type,age_bands,cancel_deadline_at,checkin_start_at,checkin_end_at) VALUES "
def mt(cap=3, start='18:40', end='19:40', bands="'20S,30S'"):
    return MT + f"(1,1,1,'저녁 모임','설명','2027-01-10 19:00',{cap},'APPROVAL',{bands},'2027-01-10 17:00','2027-01-10 {start}','2027-01-10 {end}')"
t('모임 생성 (정원 3, 체크인 -20~+40분)', mt())
t('체크인 10분 단위 아니면 거부', mt(start='18:45'), 'fail')
t('체크인 창이 집합 시간 전에 끝나면 거부', mt(start='18:30', end='18:50'), 'fail')
t('정원 1 거부', mt(cap=1), 'fail')
t('없는 연령대 값 거부', mt(bands="'TEEN'"), 'fail')
PA = "INSERT INTO participation (meeting_id,member_id,role,status) VALUES "
t('방장 참가 행', PA + "(1,1,'HOST','APPROVED')")
t('방장 행 두 번째 거부', PA + "(1,2,'HOST','APPROVED')", 'fail')
t('참가 신청 3명', PA + "(1,2,'PARTICIPANT','REQUESTED'),(1,3,'PARTICIPANT','REQUESTED'),(1,4,'PARTICIPANT','REQUESTED')")
t('진행 중 신청이 있으면 중복 신청 거부', PA + "(1,2,'PARTICIPANT','REQUESTED')", 'fail')
t('없는 모임 참가 거부 (FK)', PA + "(999,2,'PARTICIPANT','REQUESTED')", 'fail')
A = "UPDATE meeting SET approved_count = approved_count + 1 WHERE id = 1 AND approved_count < capacity; SELECT ROW_COUNT();"
t('승인 1 (2/3)', A, want='1'); t('승인 2 (3/3)', A, want='1'); t('정원 찬 뒤 승인 0건', A, want='0')
t('정원 초과 직접 갱신 거부', "UPDATE meeting SET approved_count = 4 WHERE id = 1", 'fail')
t('진행 중 모임 수 (최대 3 판단용, 체크인 마감 1분 전)', "SELECT COUNT(*) FROM meeting WHERE host_id = 1 AND status IN ('RECRUITING','FULL') AND checkin_end_at > '2027-01-10 19:39'", want='1')
t('체크인 마감이 지난 모임은 세지 않음', "SELECT COUNT(*) FROM meeting WHERE host_id = 1 AND status IN ('RECRUITING','FULL') AND checkin_end_at > '2027-01-10 19:40'", want='0')
CR = "INSERT INTO cancel_request (meeting_id,reason,eligible_count,expires_at) VALUES (1,'사정',2,'2027-01-09 12:00')"
t('취소 요청', CR); t('진행 중 취소 요청 두 번째 거부', CR, 'fail')
t('동의 투표', "INSERT INTO cancel_vote (cancel_request_id,member_id,agree) VALUES (1,2,TRUE)")
t('같은 사람 재투표 거부', "INSERT INTO cancel_vote (cancel_request_id,member_id,agree) VALUES (1,2,FALSE)", 'fail')
t('부결 후 새 요청 가능', "UPDATE cancel_request SET status='REJECTED' WHERE id=1; " + CR)
def pid(m, u): return f"(SELECT id FROM participation WHERE meeting_id={m} AND member_id={u} ORDER BY id DESC LIMIT 1)"
PE = "INSERT INTO penalty_event (member_id,type,participation_id,occurred_at) VALUES "
t('노쇼 기록 (회원2, 회원4)', PE + f"(2,'NO_SHOW',{pid(1,2)},'2027-01-10 19:40'),(4,'NO_SHOW',{pid(1,4)},'2027-01-10 19:40')")
t('같은 참가 노쇼 중복 거부', PE + f"(2,'NO_SHOW',{pid(1,2)},'2027-01-10 19:41')", 'fail')
t('회원5가 모임 2개 더 개설', MT + "(5,2,2,'러닝','설명','2027-01-05 07:00',4,'INSTANT',NULL,'2027-01-05 05:00','2027-01-05 06:50','2027-01-05 07:20'),(5,2,2,'러닝2','설명','2027-01-06 07:00',4,'INSTANT',NULL,'2027-01-06 05:00','2027-01-06 06:50','2027-01-06 07:20')")
t('회원3 늦은 취소 3회 (모임 3개)', "SET @m2=(SELECT id FROM meeting WHERE title='러닝'), @m3=(SELECT id FROM meeting WHERE title='러닝2'); " + PA + "(@m2,3,'PARTICIPANT','CANCELED'),(@m3,3,'PARTICIPANT','CANCELED'); UPDATE participation SET status='CANCELED', late_cancel=TRUE WHERE member_id=3; " + PE.replace(' VALUES ',' ') + "SELECT 3,'LATE_CANCEL',id,'2027-01-04' FROM participation WHERE member_id=3")
t('90일 노쇼 환산 (노쇼 + 늦은취소/3)', "SELECT member_id, SUM(type IN ('NO_SHOW','HOST_NO_SHOW')) + FLOOR(SUM(type='LATE_CANCEL')/3) FROM penalty_event WHERE revoked_at IS NULL AND occurred_at >= '2027-01-10 19:40' - INTERVAL 90 DAY GROUP BY member_id ORDER BY member_id", want='2\t1\n3\t1\n4\t1')
t('거절 처리', PA + "(1,5,'PARTICIPANT','REQUESTED'); UPDATE participation SET status='REJECTED' WHERE meeting_id=1 AND member_id=5")
t('거절된 모임 재신청 거부', PA + "(1,5,'PARTICIPANT','REQUESTED')", 'fail')
M2 = "(SELECT id FROM meeting WHERE title='러닝')"
CANCEL = "UPDATE participation SET status='CANCELED', late_cancel={late} WHERE member_id=4 AND status='REQUESTED' AND meeting_id=" + M2 + "; "
t('취소 1회 (늦은 취소)', PA + f"({M2},4,'PARTICIPANT','REQUESTED'); " + CANCEL.format(late='TRUE') + PE + f"(4,'LATE_CANCEL',(SELECT id FROM participation WHERE member_id=4 AND meeting_id={M2} ORDER BY id DESC LIMIT 1),'2027-01-05 06:00')")
t('재신청 대기 중 또 신청 거부', PA + f"({M2},4,'PARTICIPANT','REQUESTED'); " + PA + f"({M2},4,'PARTICIPANT','REQUESTED')", 'fail')
t('취소 2회 (늦은 취소, 같은 모임 두 번째도 기록)', CANCEL.format(late='TRUE') + PE + f"(4,'LATE_CANCEL',(SELECT id FROM participation WHERE member_id=4 AND meeting_id={M2} ORDER BY id DESC LIMIT 1),'2027-01-05 06:10'); SELECT COUNT(*) FROM penalty_event WHERE member_id=4 AND type='LATE_CANCEL'", want='2')
t('취소 3회', PA + f"({M2},4,'PARTICIPANT','REQUESTED'); " + CANCEL.format(late='FALSE'))
t('3회 취소 뒤 재신청 거부', PA + f"({M2},4,'PARTICIPANT','REQUESTED')", 'fail')
t('다른 모임 신청은 영향 없음', PA + "((SELECT id FROM meeting WHERE title='러닝2'),4,'PARTICIPANT','REQUESTED')")
t('신청 이력 조회', f"SELECT GROUP_CONCAT(CONCAT(status, IF(late_cancel,'(늦은)','')) ORDER BY id) FROM participation WHERE meeting_id={M2} AND member_id=4", want='CANCELED(늦은),CANCELED(늦은),CANCELED')
S = "INSERT INTO sanction (member_id,type,penalty_event_id,starts_at,ends_at) VALUES "
t('7일 제한 종료일 없으면 거부', S + "(2,'RESTRICT_7D',1,'2027-01-10 19:40',NULL)", 'fail')
t('경고에 종료일 있으면 거부', S + "(2,'WARNING',1,'2027-01-10 19:40','2027-01-17')", 'fail')
t('경고 제재', S + "(2,'WARNING',(SELECT id FROM penalty_event WHERE member_id=2),'2027-01-10 19:40',NULL)")
t('7일 제한 제재', S + "(3,'RESTRICT_7D',NULL,'2027-01-10 19:40','2027-01-17 19:40')")
R = "INSERT INTO report (reporter_id,type,target_member_id,target_meeting_id,target_message_id,target_participation_id,content) VALUES "
t('출석 이의', R + f"(2,'ATTENDANCE_APPEAL',NULL,NULL,NULL,{pid(1,2)},'도착했음')")
t('같은 참가 출석 이의 두 번째 거부', R + f"(2,'ATTENDANCE_APPEAL',NULL,NULL,NULL,{pid(1,2)},'다시')", 'fail')
t('이의 인정 시 노쇼 취소 후 환산 0', "UPDATE penalty_event SET revoked_at=NOW() WHERE member_id=2; UPDATE participation SET attendance='CORRECTED' WHERE meeting_id=1 AND member_id=2; SELECT COUNT(*) FROM penalty_event WHERE member_id=2 AND revoked_at IS NULL", want='0')
t('출석 이의 대상이 모임이면 거부', R + "(2,'ATTENDANCE_APPEAL',NULL,1,NULL,NULL,'x')", 'fail')
t('대상 두 개 지정 거부', R + "(2,'GENERAL',1,1,NULL,NULL,'x')", 'fail')
t('취소 이의', R + "(3,'CANCEL_APPEAL',NULL,1,NULL,NULL,'납득 불가')")
t('같은 사람 취소 이의 두 번째 거부', R + "(3,'CANCEL_APPEAL',NULL,1,NULL,NULL,'다시')", 'fail')
t('채팅 + 메시지 신고', "INSERT INTO chat_message (meeting_id,sender_id,content) VALUES (1,4,'광고'); " + R + "(2,'GENERAL',NULL,NULL,1,NULL,'광고')")
t('영구 정지 (신고 근거)', S.replace('penalty_event_id','report_id') + "(4,'BAN',(SELECT id FROM report WHERE target_message_id IS NOT NULL),'2027-01-11',NULL)")

def mk(title, day): return MT + f"(5,2,2,'{title}','설명','2027-01-{day:02d} 19:00',4,'INSTANT',NULL,'2027-01-{day:02d} 17:00','2027-01-{day:02d} 18:50','2027-01-{day:02d} 19:20')"
t('취소 유형 없이 취소 상태 거부', "UPDATE meeting SET status='CANCELED', canceled_at='2027-01-03 10:00' WHERE title='러닝2'", 'fail')
t('참가자 없는 모임 3번 취소', "; ".join(mk(f'X{i}', 20+i) for i in range(1,4)) + "; " + "; ".join(f"UPDATE meeting SET status='CANCELED', cancel_type='NO_PARTICIPANTS', canceled_at='2027-01-03 1{i}:00' WHERE title='X{i}'" for i in range(1,4)))
t('최근 24시간 참가자 없는 취소 3회 → 마지막 취소 + 24시간까지 개설 불가', "SELECT CONCAT(COUNT(*), ' ', MAX(canceled_at) + INTERVAL 24 HOUR) FROM meeting WHERE host_id=5 AND cancel_type='NO_PARTICIPANTS' AND canceled_at > '2027-01-03 13:30' - INTERVAL 24 HOUR", want='3 2027-01-04 13:00:00')
t('참가자 있는 모임 3번 동의 취소', "; ".join(mk(f'Y{i}', 24+i) for i in range(1,4)) + "; " + "; ".join(f"UPDATE meeting SET status='CANCELED', cancel_type='AGREED', canceled_at='2027-01-0{3+i} 10:00' WHERE title='Y{i}'" for i in range(1,4)))
t('최근 30일 동의 취소 3회 집계', "SELECT COUNT(*) FROM meeting WHERE host_id=5 AND cancel_type='AGREED' AND canceled_at > '2027-01-06 11:00' - INTERVAL 30 DAY", want='3')
t('개설 제한 7일 제재 (참가 제한과 별도)', S + "(5,'CREATE_RESTRICT_7D',NULL,'2027-01-06 10:00','2027-01-13 10:00'); UPDATE member SET create_restricted_until='2027-01-13 10:00' WHERE id=5; SELECT CONCAT(create_restricted_until, '/', IFNULL(restricted_until,'없음')) FROM member WHERE id=5", want='2027-01-13 10:00:00/없음')
t('개설 제한에 종료 시각 없으면 거부', S + "(5,'CREATE_RESTRICT_7D',NULL,'2027-01-06 10:00',NULL)", 'fail')
t('취소 이의 인정 → 방장 노쇼 1회 환산', PA + "((SELECT id FROM meeting WHERE title='Y1'),5,'HOST','APPROVED'); " + PE + "(5,'HOST_CANCEL',(SELECT id FROM participation WHERE role='HOST' AND member_id=5),'2027-01-04 10:00'); SELECT SUM(type IN ('NO_SHOW','HOST_NO_SHOW','HOST_CANCEL')) FROM penalty_event WHERE member_id=5 AND revoked_at IS NULL", want='1')
t('같은 모임 이의 두 번째 인정은 중복 기록 거부', PE + "(5,'HOST_CANCEL',(SELECT id FROM participation WHERE role='HOST' AND member_id=5),'2027-01-04 11:00')", 'fail')

W = "CALL withdraw_member({m}, '2027-01-20 00:00')"
t('진행 중 신청이 있으면 탈퇴 거부', W.format(m=4), 'fail')
t('탈퇴 아닌 회원의 실명 비우기 거부', "UPDATE member SET real_name=NULL WHERE id=1", 'fail')
t('탈퇴 (회원3, 7일 제한 이력 있음)', "UPDATE member SET profile_image_url='https://img.test/p3.jpg', bio='소개글' WHERE id=3; " + W.format(m=3) + "; SELECT CONCAT(status,'/',IFNULL(nickname,'NULL'),'/',IFNULL(real_name,'NULL'),'/',IFNULL(ci_hash,'NULL')) FROM member WHERE id=3", want='WITHDRAWN/NULL/NULL/NULL')
t('개인정보·프로필 사진은 1년 분리 보관', "SELECT CONCAT(real_name,'/',nickname,'/',profile_image_url,'/',purge_at) FROM withdrawn_member_archive WHERE member_id=3", want='이름3/닉3/https://img.test/p3.jpg/2028-01-20 00:00:00')
t('회원 행의 프로필 사진·소개는 즉시 비움', "SELECT CONCAT(IFNULL(profile_image_url,'NULL'),'/',IFNULL(bio,'NULL'),'/',IFNULL(password_hash,'NULL')) FROM member WHERE id=3", want='NULL/NULL/NULL')
t('제재 이력 있으면 CI 1년 재가입 제한', "SELECT CONCAT(reason,'/',expires_at) FROM rejoin_restriction WHERE ci_hash=REPEAT('3',64)", want='SANCTIONED/2028-01-20 00:00:00')
t('참가 기록은 그대로 남음', "SELECT COUNT(*) FROM participation WHERE member_id=3", want='3')
t('같은 이메일·닉네임으로 새 가입 가능', M.format(x='') + "('u3@t.dev','h','새회원','MALE','1990-01-01',REPEAT('9',64),'닉3')")
t('파기: 제재·위반·보관 정보 삭제, 처리 중 신고는 남김', "CALL purge_withdrawn_member(3); SELECT CONCAT((SELECT COUNT(*) FROM penalty_event WHERE member_id=3),',',(SELECT COUNT(*) FROM sanction WHERE member_id=3),',',(SELECT COUNT(*) FROM withdrawn_member_archive WHERE member_id=3),',',(SELECT COUNT(*) FROM report WHERE reporter_id=3))", want='0,0,0,1')
t('신고 처리 후 다시 파기하면 신고도 삭제', "UPDATE report SET status='RESOLVED' WHERE reporter_id=3; CALL purge_withdrawn_member(3); SELECT COUNT(*) FROM report WHERE reporter_id=3", want='0')
t('파기된 신고를 근거로 한 다른 회원 영구 정지는 유지', "UPDATE participation SET status='CANCELED' WHERE member_id=2 AND status IN ('REQUESTED','APPROVED'); " + W.format(m=2) + "; UPDATE report SET status='RESOLVED' WHERE reporter_id=2; CALL purge_withdrawn_member(2); SELECT CONCAT(type,'/',IFNULL(report_id,'NULL')) FROM sanction WHERE member_id=4", want='BAN/NULL')

subprocess.run(['docker','exec','erd-verify','mysql','-uroot','-pverify','-e','DROP DATABASE IF EXISTS meetup; CREATE DATABASE meetup'], capture_output=True)
good, _, err = q(open(SCHEMA, encoding='utf-8').read())
print('스키마 적용:', 'OK' if good else err); assert good
ok = 0
for name, sql, expect, want in T:
    good, out, err = q(sql)
    passed = (good if expect == 'ok' else not good) and (want is None or out.splitlines()[-1:] == [want] or out == want)
    ok += passed
    detail = '' if passed else f"  << out={out!r} err={err[:160]!r}"
    if passed and expect == 'fail':
        detail = '  ← ' + (err.split(':', 1)[-1].strip()[:90] if err else '')
    print(('PASS' if passed else 'FAIL'), name, ('' if expect=='ok' else '(거부 기대)'), detail)
print(f"\n{ok}/{len(T)} passed")
