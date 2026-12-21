# 10분 단위 검사 어노테이션 나누기 체크리스트

동작은 바꾸지 않는 리팩터링이다. 안전망은 기존 `MeetingCreateRequestTest`(체크인 시작·끝 10분 단위, 집합 시각 10분 단위·초 없음).

- [x] R1. [리팩터링] `@TenMinuteStep`을 `@TenMinuteMultiple`(정수 분이 10의 배수)과 `@OnTenMinuteMark`(시각이 10분 눈금 위, 초 이하 0)로 나누고 검사기 이름을 맞춘다
