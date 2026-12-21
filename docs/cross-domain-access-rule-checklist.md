# 다른 도메인 접근 규칙 체크리스트

서비스가 다른 도메인의 리포지토리를 직접 쓰면 "쓸 수 있는 회원·장소"라는 그 도메인의 판단과 예외 처리가 바깥에 흩어진다. 다른 도메인의 데이터는 그 도메인 `application`의 입구로만 얻게 하고, ArchUnit으로 강제한다.

동작은 바뀌지 않는다. 안전망은 기존 `MeetingCreateApiTest`(탈퇴 회원 401, 없는·숨긴 장소 404, 없는·쓰지 않는 카테고리 404)와 `MeetingCreateConcurrencyTest`(회원 잠금, 3초 초과 409).

- [x] C1. [구조] 서비스는 다른 도메인의 리포지토리를 직접 쓰지 않는다 (`MemberLock`·`PlaceReader`·`CategoryReader`로 옮긴다)
