# 입력값 오류 한국어 문구 체크리스트

`message`를 적지 않은 검사는 공용 파일 `src/main/resources/ValidationMessages.properties`의 문구를 쓴다. 이미 `message`를 적은 필드는 그대로 둔다. 문구는 2026-12-22 사용자가 승인했다.

- [x] C1. [API] 필수 문자열이 비면(`@NotBlank`) `Accept-Language`가 없거나 `ko`·`en`이어도 "필수 입력값입니다."
- [x] C2. [단위] 필수값이 없으면(`@NotNull`) "필수 입력값입니다."
- [x] C3. [단위] 길이를 넘으면(`@Size`) "{max}자까지 입력해 주세요."
- [x] C4. [단위] 날짜가 과거가 아니면(`@Past`) "오늘보다 앞선 날짜를 입력해 주세요."
- [x] C5. [단위] 이메일 형식이 틀리면(`@Email`) "이메일 형식으로 입력해 주세요."
