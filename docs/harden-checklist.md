# 참가 취소 공격 검토에서 나온 결함

- [x] C1. [시나리오] 두 방장이 서로의 신청을 동시에 거절해 교착이 나면 500이 아니라 409 REQUEST_IN_PROGRESS이고, 다시 보내면 거절된다
- [x] C2. [API] JSON이 아닌 형식을 원하는 요청(Accept)도 JSON으로 답한다. 신청은 저장됐는데 406을 받지 않는다
- [x] C3. [API] 취소도 3초까지만 기다리고 409 REQUEST_IN_PROGRESS (테스트 공백. 동작은 이미 맞다)
- [x] C4. [API] 깨진 multipart·폼 본문은 500이나 401이 아니라 415 UNSUPPORTED_MEDIA_TYPE
- [x] C5. [API] 방화벽이 거절한 주소(`//`, `;`)는 로그인한 회원에게 401이 아니라 400 INVALID_REQUEST
- [x] C6. [단위] MemberLock·MeetingLock 밖에서 난 교착·잠금 대기 초과로 409를 낼 때 원인을 경고 로그로 남긴다 (C1에서 500을 409로 바꾸며 로그가 사라졌다)
- [x] C7. [API] 상태 확인 도구가 액추에이터 전용 형식을 원해도 /actuator/health는 200이다 (C2에서 생긴 문제)
