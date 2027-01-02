# API 문서 (프런트엔드용)

기준일: 2027-01-02. 이 문서가 API의 기준이다. 같은 내용을 Claude Docs 'mapmeet API 문서'(https://claude.ai/artifact/LZ5XJ8M979rMpX7v9JMxsX)에 사본으로 둔다.

API를 추가·변경·삭제하는 PR은 이 문서도 함께 고친다. 엔드포인트마다 메서드와 경로를 코드 표기로 쓴 `###` 제목(예: ### `GET /api/categories`)이 있어야 하고, 빠지거나 없는 API가 적혀 있으면 `ApiDocsCoverageTest`가 빌드를 실패시킨다.

## 목록

| 메서드·경로 | 하는 일 | 로그인 |
|---|---|---|
| `POST /api/auth/identity-verifications/mock` | 가짜 본인인증 (local 서버만) | 불필요 |
| `POST /api/auth/signup` | 회원가입 + 자동 로그인 | 불필요 |
| `POST /api/auth/login` | 로그인 | 불필요 |
| `POST /api/auth/refresh` | 토큰 재발급 | 불필요 (리프레시 토큰 사용) |
| `POST /api/auth/logout` | 로그아웃 (이 기기만) | 불필요 (리프레시 토큰 사용) |
| `POST /api/auth/password-reset` | 비밀번호 재설정 | 불필요 |
| `POST /api/me/withdrawal` | 회원 탈퇴 | 필요 |
| `GET /api/categories` | 카테고리 목록 | 불필요 |
| `GET /api/meeting-counts` | 시군구·카테고리별 모임 수 (비회원용) | 불필요 |
| `POST /api/meetings` | 모임 개설 | 필요 |
| `GET /api/meetings` | 전체 모임 목록 (지도 대신 보는 목록) | 필요 |
| `GET /api/meetings/{meetingId}` | 모임 상세 | 필요 |
| `PUT /api/meetings/{meetingId}` | 모임 수정 (방장만) | 필요 |
| `POST /api/meetings/{meetingId}/end` | 모임 종료 (방장만) | 필요 |
| `POST /api/meetings/{meetingId}/cancel` | 모임 취소 (방장만, 참가자가 없을 때) | 필요 |
| `POST /api/meetings/{meetingId}/cancel-requests` | 모임 취소 요청 (방장만, 참가자가 있을 때) | 필요 |
| `GET /api/meetings/{meetingId}/cancel-requests/latest` | 마지막 모임 취소 요청 보기 (방장과 승인된 참가자) | 필요 |
| `POST /api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes` | 모임 취소 요청에 동의·반대 (승인된 참가자만) | 필요 |
| `POST /api/meetings/{meetingId}/participations` | 참가 신청 | 필요 |
| `POST /api/meetings/{meetingId}/participations/me/cancel` | 참가 취소 (내 신청이나 참가) | 필요 |
| `GET /api/meetings/{meetingId}/applicants` | 승인을 기다리는 신청자 목록 (방장만) | 필요 |
| `POST /api/meetings/{meetingId}/participations/{participationId}/approve` | 참가 승인 (방장만) | 필요 |
| `POST /api/meetings/{meetingId}/participations/{participationId}/reject` | 참가 거절 (방장만) | 필요 |
| `GET /api/me/meetings` | 내 모임 (개설하거나 참가한 모든 모임) | 필요 |
| `GET /api/me/meetings/past` | 지난 모임 (내 모임 중 완료·취소된 모임) | 필요 |
| `GET /api/map/places` | 지도 핀 (확대한 지도의 장소별 모임 수) | 필요 |
| `GET /api/map/regions` | 시군구 묶음 (축소한 지도의 시군구별 모임 수) | 필요 |
| `GET /api/map/provinces` | 시도 묶음 (넓게 축소한 지도의 시도별 모임 수) | 필요 |
| `GET /api/places` | 장소 검색 (지도 영역 안에서 이름으로) | 필요 |
| `GET /api/places/{placeId}/meetings` | 핀을 눌렀을 때 그 장소의 모임 목록 | 필요 |

## 공통

### 요청

- 본문은 JSON(`Content-Type: application/json`)이다. 다른 형식이면 415 `UNSUPPORTED_MEDIA_TYPE`
- 날짜는 `"1995-03-15"`, 날짜·시각은 `"2027-01-04T10:00:00"` (한국 시각, 시간대 표기 없음). 끝에 `Z`나 `+09:00`을 붙이면 400이다. JavaScript의 `toISOString()`은 UTC에 `Z`를 붙이므로 쓰지 않는다
- 본문의 값은 문서에 적힌 타입 그대로 보낸다. 서버가 비슷한 값으로 바꿔 읽지 않으므로 문자열 자리의 `123`, 숫자 자리의 `""`·`"4"`·`4.9`, enum 자리의 `1`, 날짜 자리의 `""`는 400 `INVALID_REQUEST`다. 비운 입력칸은 `""`가 아니라 `null`로 보낸다
- 로그인이 필요한 API는 헤더에 액세스 토큰을 넣는다: `Authorization: Bearer {accessToken}`. 위 목록에서 "불필요"가 아닌 API는 모두 로그인이 필요하고, 토큰이 없거나 잘못되면 401 `UNAUTHORIZED`

### 응답

성공·실패는 HTTP 상태 코드로 판단한다. 응답은 `Accept` 헤더와 상관없이 늘 JSON이다. 성공 본문은 `data`, 실패 본문은 `error` 아래에 있고 상태 코드와 항상 짝이 맞는다. 본문이 없는 성공은 204다.

```json
{"data": {"accessToken": "...", "refreshToken": "..."}}
{"data": [{"id": 1, "code": "FOOD", "name": "맛집"}]}
```

페이징 목록은 `data` 옆에 `page`가 붙는다. 기본은 다음 페이지가 있는지(`hasNext`)만 알리고, 전체 개수(`totalElements`)는 꼭 필요한 화면의 API에만 붙는다.

```json
{"data": [...], "page": {"number": 2, "size": 20, "hasNext": true}}
```

페이징 쿼리 파라미터는 `page`(1부터, 기본 1)와 `size`(기본 20, 최대 100)다. 범위 밖이면 400 `VALIDATION_FAILED`, 숫자가 아니면 400 `INVALID_REQUEST`.

### 오류

```json
{"error": {"code": "VALIDATION_FAILED", "message": "입력값을 다시 확인해 주세요.", "fieldErrors": [{"field": "nickname", "message": "닉네임은 한글·영문·숫자로 2~12자까지 입력해 주세요."}]}}
```

- 화면 분기는 `code`로 한다. `message`는 사용자에게 그대로 보여 줘도 되는 문장이다
- `fieldErrors`는 입력값 오류(`VALIDATION_FAILED`)일 때만 붙는다. 입력칸 옆에 `message`를 보여 주면 된다

모든 API에서 날 수 있는 오류:

| 상태 | code | 언제 |
|---|---|---|
| 400 | `INVALID_REQUEST` | 본문·파라미터를 읽을 수 없음 (JSON 문법 오류, 없는 enum 값, 숫자 자리에 문자열이나 소수, enum 자리에 숫자, 시각 끝의 `Z`, UTF-8이 아닌 글자, 짝이 깨진 이모지). 주소에 `//`나 `;`, `%2F`처럼 쓸 수 없는 글자가 있음 |
| 400 | `VALIDATION_FAILED` | 입력값 규칙 위반 (`fieldErrors` 참고) |
| 401 | `UNAUTHORIZED` | 로그인이 필요한 API에 토큰이 없거나 잘못됨·만료됨. 탈퇴한 회원의 남은 토큰 |
| 403 | `BANNED_MEMBER` | 로그인이 필요한 API에 영구 정지된 회원의 남은 토큰을 보냄. `message`를 보여 주고, 저장한 토큰을 지운 뒤 로그인 화면으로 보낸다 |
| 403 | `ACCESS_DENIED` | 권한 없음 (운영자 전용 API 등) |
| 404 | `NOT_FOUND` | 없는 주소 |
| 405 | `METHOD_NOT_ALLOWED` | 받지 않는 HTTP 메서드 |
| 409 | `REQUEST_IN_PROGRESS` | 동시에 들어온 다른 요청에 밀려 처리하지 못함. 저장된 것이 없으니 잠시 뒤 그대로 다시 보낸다 |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | JSON이 아닌 본문 |
| 500 | `INTERNAL_ERROR` | 서버 오류. 잠시 후 다시 시도 |
| 503 | `SERVER_BUSY` | 요청이 몰리거나 서버에 문제가 있어 5초 안에 처리를 시작하지 못함. `message`를 보여 주고, 잠시 뒤 그대로 다시 보낸다 (모임 개설은 같은 `Idempotency-Key`로) |

API별 오류는 아래 각 절에 있다.

### 토큰

- 액세스 토큰: 30분 유효. 로그인이 필요한 API의 `Authorization` 헤더에 넣는다
- 리프레시 토큰: 14일 유효, 43자. 액세스 토큰이 만료되면(401) `POST /api/auth/refresh`로 둘 다 새로 받는다. 안전한 저장소(Keychain, Keystore 등)에 보관한다
- 재발급하면 리프레시 토큰도 새것으로 바뀌고 이전 것은 다시 쓸 수 없다. 이미 쓴 리프레시 토큰이 다시 오면 탈취로 보고 그 기기의 로그인을 끊는다. 그래서 **재발급 요청은 한 번에 하나씩** 보낸다 (여러 요청이 동시에 401을 받으면 재발급 한 번을 기다렸다가 새 토큰으로 다시 보낸다)
- 다른 기기의 로그인은 서로 영향이 없다

## 회원·인증

### `POST /api/auth/identity-verifications/mock`

프로토타입용 가짜 본인인증. 실제 서비스에서는 앱이 본인인증 업체 화면에서 인증을 마치고 인증 ID를 받는데, 그 과정을 이 API가 대신한다. **local 프로필 서버에만 있다** (다른 서버에서는 404).

요청:

| 필드 | 타입 | 규칙 |
|---|---|---|
| `realName` | string | 필수, 50자까지 |
| `gender` | string | 필수. `MALE` 또는 `FEMALE` |
| `birthDate` | date | 필수, 오늘보다 앞 |
| `phoneNumber` | string | 필수. `010`으로 시작하는 숫자 11자리 |

```json
{"realName": "홍길동", "gender": "MALE", "birthDate": "1995-03-15", "phoneNumber": "01012345678"}
```

응답 201:

```json
{"data": {"identityVerificationId": "..."}}
```

- 같은 휴대폰 번호는 같은 사람으로 본다 (같은 번호로 두 번 가입할 수 없다)
- 인증 ID는 10분 동안 가입·비밀번호 재설정에 쓸 수 있다. 서버를 다시 켜면 사라진다

### `POST /api/auth/signup`

회원가입. 성공하면 바로 로그인된 상태로 토큰을 돌려준다.

요청:

| 필드 | 타입 | 규칙 |
|---|---|---|
| `identityVerificationId` | string | 필수. 본인인증에서 받은 ID |
| `email` | string | 필수, 이메일 형식, 255자까지. 앞뒤 공백을 지우고 소문자로 저장 |
| `password` | string | 필수. 10~64자, 영문과 숫자를 1자 이상씩. 공백 없는 특수문자 가능, 한글·공백 불가. 이메일과 같으면 안 됨 |
| `nickname` | string | 필수. 2~12자, 한글(완성형)·영문·숫자 |
| `agreements` | string[] | 필수. 동의한 항목. 필수 4개(`TERMS_OF_SERVICE`, `PRIVACY_COLLECTION`, `CI_RETENTION`, `LOCATION_SERVICE`)와 선택 `MARKETING` |

```json
{
  "identityVerificationId": "...",
  "email": "user@example.com",
  "password": "abcd123456",
  "nickname": "길동",
  "agreements": ["TERMS_OF_SERVICE", "PRIVACY_COLLECTION", "CI_RETENTION", "LOCATION_SERVICE"]
}
```

응답 201:

```json
{"data": {"memberId": 1, "accessToken": "...", "refreshToken": "..."}}
```

- 실명·성별·생년월일은 본인인증 결과에서 가져오므로 보내지 않는다
- 가입에 실패하면(중복 등) 10분 안에서는 같은 인증 ID로 다시 시도할 수 있다

| 상태 | code | 언제 |
|---|---|---|
| 400 | `IDENTITY_VERIFICATION_NOT_FOUND` | 없는 인증 ID |
| 400 | `IDENTITY_VERIFICATION_EXPIRED` | 본인인증 후 10분이 지남 → 본인인증부터 다시 |
| 400 | `REQUIRED_AGREEMENT_MISSING` | 필수 동의 4개 중 하나라도 빠짐 |
| 400 | `PASSWORD_SAME_AS_EMAIL` | 비밀번호가 이메일과 같음 |
| 403 | `UNDERAGE` | 만 19세 미만 (생일 당일부터 가입 가능, 2월 29일생은 평년엔 3월 1일부터) |
| 403 | `REJOIN_RESTRICTED` | 탈퇴 전 제재 이력으로 재가입 제한 기간 |
| 409 | `ALREADY_REGISTERED` | 같은 사람이 이미 가입함 → 로그인 화면으로 |
| 409 | `DUPLICATE_EMAIL` | 이미 쓰는 이메일 (대소문자 구분 없음) |
| 409 | `DUPLICATE_NICKNAME` | 이미 쓰는 닉네임 (대소문자 구분 없음) |

### `POST /api/auth/login`

요청:

| 필드 | 타입 | 규칙 |
|---|---|---|
| `email` | string | 필수, 255자까지. 앞뒤 공백을 지우고 소문자로 바꿔 찾음 |
| `password` | string | 필수, 64자까지 |

응답 200:

```json
{"data": {"accessToken": "...", "refreshToken": "..."}}
```

| 상태 | code | 언제 |
|---|---|---|
| 401 | `INVALID_CREDENTIALS` | 이메일이 없거나 비밀번호가 틀림 (둘을 구분하지 않는다). 로그인을 처리하는 사이 비밀번호가 재설정된 경우도 같다 |
| 403 | `BANNED_MEMBER` | 영구 정지된 계정 |

기간 제한(7일·30일)을 받은 회원도 로그인할 수 있다.

### `POST /api/auth/refresh`

액세스 토큰이 만료됐을 때 토큰 둘을 새로 받는다. 요청은 한 번에 하나씩 (위 "토큰" 절).

요청 (`refreshToken`은 필수, 43자까지):

```json
{"refreshToken": "..."}
```

응답 200:

```json
{"data": {"accessToken": "...", "refreshToken": "..."}}
```

| 상태 | code | 언제 |
|---|---|---|
| 401 | `INVALID_REFRESH_TOKEN` | 없는·만료된·이미 쓴 리프레시 토큰 → 저장한 토큰을 지우고 로그인 화면으로 |
| 403 | `BANNED_MEMBER` | 영구 정지된 계정 |

### `POST /api/auth/logout`

이 기기의 로그인만 끝낸다. 다른 기기는 그대로 로그인되어 있다.

요청 (`refreshToken`은 필수, 43자까지):

```json
{"refreshToken": "..."}
```

응답 204 (본문 없음). 이미 로그아웃했거나 없는 토큰이어도 204다. 이미 받은 액세스 토큰은 만료(최대 30분)까지 서버가 받아 주므로, 앱은 로그아웃하면 두 토큰을 모두 지운다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 409 | `REQUEST_IN_PROGRESS` | 같은 회원의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 다시 보낸다 |

### `POST /api/auth/password-reset`

비밀번호를 잊은 회원이 본인인증을 다시 하고 새 비밀번호를 정한다. 이메일은 받지 않는다 (본인인증한 사람으로 회원을 찾는다).

요청:

| 필드 | 타입 | 규칙 |
|---|---|---|
| `identityVerificationId` | string | 필수. 본인인증에서 받은 ID |
| `newPassword` | string | 필수. 가입 때 비밀번호와 같은 형식 |

응답 204 (본문 없음). 성공하면 모든 기기의 로그인이 끊기므로, 새 비밀번호로 다시 로그인하게 한다.

| 상태 | code | 언제 |
|---|---|---|
| 400 | `IDENTITY_VERIFICATION_NOT_FOUND` | 없는 인증 ID |
| 400 | `IDENTITY_VERIFICATION_EXPIRED` | 본인인증 후 10분이 지남 |
| 400 | `PASSWORD_SAME_AS_EMAIL` | 새 비밀번호가 이메일과 같음 |
| 400 | `PASSWORD_SAME_AS_CURRENT` | 지금 비밀번호와 같음 |
| 403 | `BANNED_MEMBER` | 영구 정지된 계정 |
| 404 | `MEMBER_NOT_FOUND` | 본인인증한 사람으로 가입한 회원이 없음 → 가입 화면으로 |
| 409 | `REQUEST_IN_PROGRESS` | 처리하는 사이 같은 회원의 다른 재설정이 먼저 끝났거나, 같은 회원의 앞선 요청에 밀려 차례가 오지 않음. 이 요청의 비밀번호는 저장되지 않음. 그대로 다시 보내지 말고 새 비밀번호로 로그인해 본 뒤, 안 되면 다시 재설정하게 한다 |

### `POST /api/me/withdrawal`

회원 탈퇴. 로그인이 필요하다. 되돌릴 수 없으므로 비밀번호를 다시 받는다.

| 필드 | 타입 | 규칙 |
|---|---|---|
| `password` | string | 필수. 지금 비밀번호, 64자까지 |

응답 204 (본문 없음). 저장한 토큰을 모두 지우고 로그인 화면으로 보낸다. 다른 기기에서도 바로 이용할 수 없다.

- 탈퇴하면 다른 회원에게는 '탈퇴한 회원'으로 보인다. 지난 모임과 참가·출석 기록은 남는다
- 이용 제한을 받은 적이 있거나 모임 개설 제한 중에 탈퇴하면 일정 기간 다시 가입할 수 없다 (가입의 `REJOIN_RESTRICTED`)
- 응답을 받지 못해 다시 보냈을 때 401 `UNAUTHORIZED`면 이미 탈퇴했거나 액세스 토큰이 만료된 것이다. 토큰을 재발급해 보고, 되면 아직 탈퇴되지 않았으니 새 토큰으로 다시 보낸다. 안 되면 탈퇴했다고 알리지 말고 로그인 화면으로 보낸다

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `WRONG_PASSWORD` | 비밀번호가 맞지 않음 | 비밀번호 칸 옆에 `message`를 보여 준다. 로그아웃하지 않는다 |
| 409 | `WITHDRAW_ACTIVE_MEETING` | 아직 끝나지 않은 모임이 있음 (연 모임, 참가한 모임, 승인을 기다리는 신청) | `message`를 보여 주고 내 모임으로 보낸다. 연 모임은 취소하거나 종료하고, 참가한 모임과 신청은 취소한 뒤 탈퇴한다. 참가를 취소할 수 없는 때(집합 10분 전부터)면 모임이 끝난 뒤 탈퇴할 수 있다고 안내한다 |
| 409 | `REQUEST_IN_PROGRESS` | 처리하는 사이 비밀번호나 신청한 모임의 마감이 바뀌었거나, 같은 회원이나 신청한 모임의 앞선 요청에 밀려 차례가 오지 않음. 탈퇴되지 않음 | 비밀번호를 다시 입력하게 한다 |

## 카테고리

### `GET /api/categories`

모임 카테고리 목록. 로그인 없이 부를 수 있다.

응답 200:

```json
{"data": [
  {"id": 1, "code": "FOOD", "name": "맛집"},
  {"id": 2, "code": "SPORTS", "name": "운동"},
  {"id": 3, "code": "TALK", "name": "대화"},
  {"id": 4, "code": "ETC", "name": "기타"}
]}
```

순서는 화면에 보여 줄 순서다.

`code`는 바뀌지 않는 값이니 화면 분기(아이콘 등)는 `code`로 하고, 보여 줄 글자는 `name`을 쓴다.

## 모임

### `POST /api/meetings`

모임을 연다. 로그인한 회원이 방장이 되고, 방장은 승인된 참가자로 정원에 포함된다.

요청 헤더:

| 헤더 | 규칙 |
|---|---|
| `Idempotency-Key` | 필수. UUID(36자). 개설 화면을 열 때 하나 만들고, 그 화면에서 다시 보내는 요청(버튼 연타, 응답 없음 뒤 재전송)에는 같은 값을 쓴다. 새 모임을 만들려면 화면을 다시 열어 새 값을 만든다 |

요청:

| 필드 | 타입 | 규칙 |
|---|---|---|
| `placeId` | number | 필수. 장소 검색에서 고른 장소 ID |
| `categoryId` | number | 필수. `GET /api/categories`의 `id` |
| `title` | string | 필수, 30자까지 |
| `description` | string | 필수, 2000자까지 |
| `meetAt` | datetime | 필수. 집합 시각. 10분 단위, 초 없음 (예: `19:00`, `19:10`). 오늘부터 2개월 뒤 날짜까지. 연도가 2000~2099년 밖이면 `VALIDATION_FAILED` |
| `capacity` | number \| null | 방장 포함 2~999명. `null`이면 정원 제한 없음 (마감되지 않고 신청 마감까지 모집) |
| `joinType` | string | 필수. `APPROVAL`(방장 승인) 또는 `INSTANT`(바로 참가) |
| `genderCondition` | string | 필수. `ANY`, `MALE`, `FEMALE` |
| `ageBands` | string[] | `TWENTIES`, `THIRTIES`, `FORTIES`, `FIFTY_PLUS` 중 여러 개. 비우거나 `null`이면 연령 무관 (만 나이 기준) |
| `deadlineHoursBefore` | number | 필수. 신청 마감(= 무료 취소 기한)을 집합 몇 시간 전으로 할지. 1~24 정수 |
| `checkinStartMinutesBefore` | number | 필수. 체크인 시작을 집합 몇 분 전으로 할지. 0~60, 10분 단위 |
| `checkinEndMinutesAfter` | number | 필수. 체크인 끝(노쇼 판정)을 집합 몇 분 뒤로 할지. 10~60, 10분 단위 |
| `kakaoMapUrl` | string \| null | 선택. `https://place.map.kakao.com/` 또는 `https://kko.to/`로 시작, 500자까지 |

```json
{
  "placeId": 12,
  "categoryId": 1,
  "title": "저녁 모임",
  "description": "같이 저녁 먹어요",
  "meetAt": "2027-01-10T19:00:00",
  "capacity": 4,
  "joinType": "APPROVAL",
  "genderCondition": "ANY",
  "ageBands": [],
  "deadlineHoursBefore": 2,
  "checkinStartMinutesBefore": 20,
  "checkinEndMinutesAfter": 40,
  "kakaoMapUrl": null
}
```

응답 201:

```json
{"data": {"meetingId": 1}}
```

같은 `Idempotency-Key`로 다시 보내면 모임을 새로 만들지 않고 처음 만든 모임의 `meetingId`를 201로 돌려준다. 그 사이 진행 중 모임이 3개가 되었어도 마찬가지다. 응답을 못 받았을 때는 같은 키로 다시 보내면 된다.

단, 처음과 같은 내용일 때만이다. 같은 키로 한 칸이라도 바꿔 보내면 새 모임을 만들지도, 처음 모임을 고치지도 않고 422 `IDEMPOTENCY_KEY_REUSED`를 준다. `ageBands`의 순서만 다른 것은 같은 내용으로 본다. 바꾼 값이 입력 규칙에 맞지 않으면 400 `VALIDATION_FAILED`가 먼저 나온다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 404 | `PLACE_NOT_FOUND` | 없는 장소이거나, 원본 데이터에서 사라져 숨긴 장소 | 장소를 다시 고르게 한다 |
| 404 | `CATEGORY_NOT_FOUND` | 없거나 쓰지 않는 카테고리 | 카테고리 목록을 다시 불러온다 |
| 400 | `APPLICATION_DEADLINE_PASSED` | 집합 시각에서 신청 마감 시간을 뺀 시각이 이미 지남 | 집합 시각이나 신청 마감 시간을 바꾸게 한다 |
| 400 | `MEET_AT_TOO_FAR` | 집합 날짜가 오늘에서 2개월 뒤 날짜를 넘음 (예: 10/25부터 12/25 모임을 열 수 있음) | 날짜 선택을 2개월 뒤까지로 막는다 |
| 400 | `HOST_NOT_ELIGIBLE` | 방장 본인이 고른 성별·연령대 조건에 맞지 않음 (나이는 모임 날짜 기준 만 나이) | 방장 성별·나이에 맞는 조건만 고를 수 있게 한다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 403 | `MEMBER_RESTRICTED` | 노쇼 등으로 7일·30일 이용 제한 중 (참가와 개설 모두 막힘) | `message`를 보여 주고 개설 화면을 닫는다 |
| 403 | `CREATE_RESTRICTED` | 모임을 자주 만들고 취소해 개설만 제한된 기간 | `message`를 보여 주고 개설 화면을 닫는다 |
| 403 | `BANNED_MEMBER` | 영구 정지된 계정 | 저장한 토큰을 지우고 로그인 화면으로 |
| 409 | `ACTIVE_MEETING_LIMIT` | 진행 중인 모임(모집중·마감이면서 체크인 마감 전)이 이미 3개 | 체크인이 끝나거나 모임이 종료·취소된 뒤 다시 열 수 있다고 안내 |
| 409 | `HOST_SCHEDULE_CONFLICT` | 방장에게 같은 집합 시각의 모집중·마감 모임이 이미 있음 (장소는 상관없음) | 집합 시각을 바꾸게 한다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 회원의 앞선 개설 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 **같은 `Idempotency-Key`로** 다시 보낸다. 앞 요청이 성공했으면 그 모임을 받는다 |
| 400 | `INVALID_IDEMPOTENCY_KEY` | `Idempotency-Key` 헤더가 없거나 UUID 형식이 아님 | 화면 버그. 개설 화면을 열 때 UUID를 만들어 붙인다 |
| 422 | `IDEMPOTENCY_KEY_REUSED` | 이미 모임을 만든 `Idempotency-Key`로 내용을 바꿔 다시 보냄 | `message`를 보여 주고 내 모임으로 보낸다. 바꾼 내용은 저장되지 않았으니 처음 만든 모임을 수정하게 한다. 그대로 다시 보내지 않는다 |

### `GET /api/meetings`

지도 대신 목록 화면에서 보는 전체 모임을 준다. 지도 영역과 상관없이 전국의 모임이 나오고, 집합 시각이 가까운 순서다. 보이는 모임의 기준과 필터는 지도와 같다.

쿼리 파라미터:

| 이름 | 타입 | 규칙 |
|---|---|---|
| `applicableOnly` | boolean | 선택, 기본 `true`. 아래 '지도'의 '보기 파라미터' 참고 |
| `categoryId`, `from`, `to` | number(반복), date, date | 선택. 아래 '지도'의 '필터 파라미터' 참고. 지도와 목록을 오갈 때 고른 필터를 그대로 보낸다 |
| `page`, `size` | number | 선택. 공통 페이징 규칙 (1부터, 기본 20, 최대 100) |

```
GET /api/meetings?categoryId=1&categoryId=2&from=2027-01-08&to=2027-01-10
```

응답 200 (맞는 모임이 없으면 `data`가 빈 배열):

```json
{
  "data": [
    {
      "meetingId": 31,
      "title": "저녁 모임",
      "category": {"code": "FOOD", "name": "맛집"},
      "place": {"placeId": 12, "name": "을지로 골뱅이", "provinceName": "서울특별시", "districtName": "중구"},
      "meetAt": "2027-01-10T19:00:00",
      "capacity": 4,
      "approvedCount": 2,
      "status": "RECRUITING",
      "applicationClosed": false
    }
  ],
  "page": {"number": 1, "size": 20, "hasNext": false}
}
```

- `place.provinceName`, `place.districtName`: 시도와 시군구 이름. 시군구 정보가 없는 장소면 둘 다 `null`이니 장소 이름만 보여 준다. 이런 모임은 시군구·시도 묶음의 수에는 없지만 목록에는 나온다
- 세종은 `districtName`도 `세종특별자치시`라 시도 이름과 같다. 두 이름이 같으면 한 번만 보여 준다
- 나머지 필드는 `GET /api/places/{placeId}/meetings`와 같다

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 종료일이 시작일보다 빠르거나 날짜가 범위 밖 (`fieldErrors`의 `period`) | `message`를 날짜 선택 옆에 보여 준다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |

### `GET /api/meetings/{meetingId}`

모임 상세를 준다. 취소·종료된 모임도 볼 수 있다 (참가했던 모임을 다시 열 때).

응답 200:

```json
{
  "data": {
    "meetingId": 31,
    "title": "저녁 모임",
    "description": "같이 저녁 먹어요",
    "category": {"id": 1, "code": "FOOD", "name": "맛집"},
    "place": {"placeId": 12, "name": "을지로 골뱅이", "roadAddress": "서울특별시 중구 세종대로 110", "latitude": 37.5665, "longitude": 126.978},
    "host": {"memberId": 7, "nickname": "골뱅이러버", "admin": false},
    "meetAt": "2027-01-10T19:00:00",
    "capacity": 4,
    "approvedCount": 2,
    "joinType": "APPROVAL",
    "genderCondition": "ANY",
    "ageBands": ["TWENTIES", "THIRTIES"],
    "cancelDeadlineAt": "2027-01-10T17:00:00",
    "checkinStartAt": "2027-01-10T18:40:00",
    "checkinEndAt": "2027-01-10T19:40:00",
    "status": "RECRUITING",
    "applicationClosed": false,
    "kakaoMapUrl": null
  }
}
```

- `place.roadAddress`: 도로명주소가 없는 장소면 `null`
- `host.nickname`: 탈퇴한 회원이면 `null`. 화면은 '탈퇴한 회원'으로 보여 준다
- `host.admin`: `true`면 닉네임 옆에 운영자 배지를 단다
- `capacity`: `null`이면 정원 제한 없음. `ageBands`: 비어 있으면 연령 무관
- `cancelDeadlineAt`: 신청 마감이자 무료 취소 기한
- `status`: `RECRUITING`(모집중), `FULL`(정원 참), `ENDED`(종료), `CANCELED`(취소)
- `applicationClosed`: 서버 시각 기준으로 신청 마감 시각이 지났으면 `true`. 휴대폰 시계로 계산하지 말고 이 값으로 '신청 마감'을 표시한다

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아가고 목록을 다시 불러온다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |

### `PUT /api/meetings/{meetingId}`

방장이 모임을 고친다. 집합 시각 전까지만 할 수 있다.

요청 본문은 `POST /api/meetings`와 같은 칸, 같은 규칙이다(`Idempotency-Key` 헤더는 필요 없다). **바꾸지 않는 칸도 지금 값으로 모두 보낸다.** `capacity`를 빼거나 `null`로 보내면 정원 제한 없음으로 바뀐다.

`deadlineHoursBefore`, `checkinStartMinutesBefore`, `checkinEndMinutesAfter`의 지금 값은 모임 상세의 `meetAt`과 `cancelDeadlineAt`, `checkinStartAt`, `checkinEndAt`의 차이로 구한다. `placeId`와 `categoryId`는 상세의 `place.placeId`와 `category.id`다.

승인된 참가자가 없으면 모든 칸을 바꿀 수 있다. 승인된 참가자가 있으면(`approvedCount`가 2 이상) `description`과 `capacity`만 바꿀 수 있고, 나머지 칸은 지금 값과 같아야 한다. 정원은 `approvedCount`보다 적게 줄일 수 없다. 정원을 늘리거나 제한을 없애면 `FULL`이던 모임이 `RECRUITING`으로 돌아가고, `approvedCount`까지 줄이면 `FULL`이 된다.

일시(집합 시각, 신청 마감, 체크인 시간)·장소·카테고리는 바꿀 때만 개설과 같은 검사를 받는다. 신청 마감이 지난 뒤에도 일시를 그대로 두면 다른 칸을 고칠 수 있다.

승인 대기 중인 신청은 수정해도 그대로 남는다. 다만 신청 마감이 이미 지났다면 남은 신청은 거절된 것이라, 일시를 뒤로 미뤄도 되살아나지 않는다. 그 회원은 다시 신청할 수 있다.

응답 204 (본문 없음). 바뀐 모임은 모임 상세를 다시 불러온다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 403 | `NOT_MEETING_HOST` | 방장이 아님 | 수정 버튼을 방장에게만 보여 준다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 409 | `MEETING_NOT_EDITABLE` | 집합 시각이 됐거나, 종료·취소된 모임 | `message`를 보여 주고 수정 화면을 닫는다 |
| 409 | `MEETING_HAS_PARTICIPANTS` | 승인된 참가자가 있는데 설명·정원이 아닌 칸을 바꿈 | 모임 상세를 다시 불러오고 설명·정원 칸만 열어 둔다 |
| 409 | `CAPACITY_BELOW_APPROVED` | 정원을 현재 인원보다 적게 줄임 | 모임 상세를 다시 불러와 `approvedCount` 이상만 고르게 한다 |
| 404 | `PLACE_NOT_FOUND` | 바꾼 장소가 없거나, 원본 데이터에서 사라져 숨긴 장소 | 장소를 다시 고르게 한다 |
| 404 | `CATEGORY_NOT_FOUND` | 바꾼 카테고리가 없거나 쓰지 않는 카테고리 | 카테고리 목록을 다시 불러온다 |
| 400 | `APPLICATION_DEADLINE_PASSED` | 일시를 바꿨는데 새 신청 마감 시각이 이미 지남 | 집합 시각이나 신청 마감 시간을 다시 고르게 한다 |
| 400 | `MEET_AT_TOO_FAR` | 바꾼 집합 날짜가 오늘에서 2개월 뒤 날짜를 넘음 | 날짜 선택을 2개월 뒤까지로 막는다 |
| 400 | `HOST_NOT_ELIGIBLE` | 방장 본인이 성별·연령대 조건에 맞지 않음 (나이는 모임 날짜 기준 만 나이) | 방장 성별·나이에 맞는 조건만 고를 수 있게 한다 |
| 409 | `HOST_SCHEDULE_CONFLICT` | 바꾼 집합 시각에 방장의 다른 모집중·마감 모임이 있음 | 집합 시각을 바꾸게 한다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 모임의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음. 또는 일시를 바꾸는데 신청 마감이 지난 신청을 아직 거절하지 못함 | 잠시 뒤 다시 보낸다 |

### `POST /api/meetings/{meetingId}/end`

방장이 모임을 종료한다. 체크인 마감 시각(`checkinEndAt`)부터 할 수 있다. 요청 본문은 없다.

종료하면 `status`가 `ENDED`가 되고 되돌릴 수 없다. 방장이 종료하지 않은 모임은 집합 시각에서 48시간이 지나면 자동으로 종료된다.

응답 204 (본문 없음). 모임 상세와 내 모임을 다시 불러온다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 403 | `NOT_MEETING_HOST` | 방장이 아님 | 종료 버튼을 방장에게만 보여 준다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 409 | `MEETING_NOT_ACTIVE` | 이미 종료·취소된 모임 (자동 종료 포함) | 모임 상세를 다시 불러온다 |
| 409 | `MEETING_END_TOO_EARLY` | 체크인 마감 시각 전 | 종료 버튼을 `checkinEndAt`부터 보여 준다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 모임의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 다시 보낸다 |

### `POST /api/meetings/{meetingId}/cancel`

방장이 승인된 참가자가 없는 모임을 취소한다. 종료·취소되지 않은 모임이면 집합 시각이 지났어도 할 수 있다. 집합 48시간이 지나 내 모임에 완료(`COMPLETED`)로 나오는 모임은 취소할 수 없다. 요청 본문은 없다.

승인을 기다리는 신청이 있으면 취소할 수 없다. 방장이 신청을 모두 거절한 뒤 취소한다. 신청 마감이 지난 신청은 이미 거절된 것이라 취소를 막지 않는다.

취소하면 `status`가 `CANCELED`가 되고 되돌릴 수 없다. 24시간 안에 3번 취소하면 마지막 취소부터 24시간 동안 모임을 만들 수 없다(`POST /api/meetings`가 `CREATE_RESTRICTED`).

승인된 참가자가 있는 모임은 참가자의 동의를 받아야 한다. `POST /api/meetings/{meetingId}/cancel-requests`를 쓴다.

응답 204 (본문 없음). 모임 상세와 내 모임을 다시 불러온다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 403 | `NOT_MEETING_HOST` | 방장이 아님 | 취소 버튼을 방장에게만 보여 준다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 409 | `MEETING_NOT_ACTIVE` | 이미 종료·취소된 모임 (자동 종료 포함), 또는 집합 48시간이 지난 모임 | 모임 상세를 다시 불러온다. 집합 48시간이 지났으면 `status`가 아직 `RECRUITING`·`FULL`이어도 취소 버튼을 숨긴다 |
| 409 | `CANCEL_REQUIRES_AGREEMENT` | 승인된 참가자가 있음 | 모임 상세를 다시 불러오고, 취소 사유를 적어 동의를 구하는 화면으로 보낸다 |
| 409 | `PENDING_APPLICATIONS_EXIST` | 승인을 기다리는 신청이 있음 | `message`를 보여 주고 신청자 목록으로 보낸다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 회원이나 같은 모임의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음. 또는 신청 마감이 지난 신청을 아직 거절하지 못함 | 잠시 뒤 다시 보낸다 |

### `POST /api/meetings/{meetingId}/cancel-requests`

승인된 참가자가 있는 모임을 취소하려고 방장이 참가자에게 동의를 구한다. 모임은 바로 취소되지 않는다. 방장을 뺀 승인된 참가자의 과반이 동의하면 취소된다.

| 필드 | 타입 | 규칙 |
|---|---|---|
| `reason` | string | 필수. 취소 사유, 500자까지. 참가자에게 그대로 보인다 |

요청은 2시간 뒤에 끝난다. 그때까지 응답하지 않은 참가자는 동의한 것으로 본다. 집합까지 2시간 10분이 남지 않았으면 집합 시각에 끝나고, 이때는 응답하지 않은 참가자를 동의로 세지 않는다. 그 전에 과반이 직접 동의해야 취소된다. 집합 시각이 될 때까지 결과가 나오지 않은 요청은 모두 거절된다.

집합 시각 전까지만 요청할 수 있다. 한 모임에 진행 중인 요청은 하나뿐이고, 거절된 뒤에는 다시 요청할 수 있다. 승인을 기다리는 신청이 있어도 요청할 수 있다.

동의를 받은 취소가 최근 30일에 3번이면 마지막 취소부터 7일 동안 모임을 만들 수 없다(`POST /api/meetings`가 `CREATE_RESTRICTED`). 취소를 요청하기 전에 방장에게 알린다.

결과가 날 때까지 새 참가 신청과 방장의 승인은 막힌다(`CANCEL_REQUEST_IN_PROGRESS`). 신청 거절과 참가 취소는 그대로 할 수 있다.

응답 201:

```json
{"data": {"cancelRequestId": 7}}
```

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 사유가 비었거나 500자를 넘음 | 입력칸 옆에 `fieldErrors`를 보여 준다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 403 | `NOT_MEETING_HOST` | 방장이 아님 | 취소 버튼을 방장에게만 보여 준다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 409 | `MEETING_NOT_ACTIVE` | 이미 종료·취소된 모임 | 모임 상세를 다시 불러온다 |
| 409 | `CANCEL_REQUEST_NOT_NEEDED` | 승인된 참가자가 없음 | 모임 상세를 다시 불러오고 `POST /api/meetings/{meetingId}/cancel`로 취소하게 한다 |
| 409 | `CANCEL_REQUEST_TOO_LATE` | 집합 시각이 됨 | 취소 요청 버튼을 집합 시각(`meetAt`) 전까지만 보여 준다 |
| 409 | `CANCEL_REQUEST_IN_PROGRESS` | 이미 진행 중인 요청이 있음. 응답을 받지 못해 다시 보낸 경우도 이 오류다 | `GET /api/meetings/{meetingId}/cancel-requests/latest`로 진행 중인 요청을 보여 준다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 모임의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 다시 보낸다 |

### `GET /api/meetings/{meetingId}/cancel-requests/latest`

이 모임의 마지막 취소 요청을 본다. 방장과 승인된 참가자만 볼 수 있고, 모임이 취소된 뒤에도 볼 수 있다.

응답 200:

```json
{
  "data": {
    "cancelRequestId": 7,
    "reason": "갑자기 일이 생겼어요",
    "status": "PENDING",
    "expiresAt": "2027-01-04T12:00:00",
    "silenceCountsAsAgreement": true,
    "myVote": null
  }
}
```

| 필드 | 설명 |
|---|---|
| `status` | `PENDING`(진행 중), `APPROVED`(동의를 얻어 모임이 취소됨), `REJECTED`(거절되어 모임이 그대로임) |
| `expiresAt` | 이 시각이 되면 투표를 받지 않고 결과를 낸다. 결과가 나오기까지 1분쯤 걸릴 수 있어 그동안은 `PENDING`이다 |
| `silenceCountsAsAgreement` | `true`면 끝날 때까지 응답하지 않은 참가자를 동의로 센다. `false`면 과반이 직접 동의해야 취소된다. 참가자에게 이 사실을 알린다 |
| `myVote` | 내 표. 동의 `true`, 반대 `false`, 아직 투표하지 않았으면 `null`. 방장은 늘 `null` |

누가 반대했는지 짐작할 수 있어 표 수는 주지 않는다. 투표 버튼은 `status`가 `PENDING`이고 `expiresAt` 전이며 `myVote`가 `null`인 참가자에게만 보여 준다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |
| 403 | `NOT_MEETING_PARTICIPANT` | 방장도 승인된 참가자도 아님 | 방장과 승인된 참가자에게만 불러온다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 404 | `CANCEL_REQUEST_NOT_FOUND` | 취소를 요청한 적이 없음 | 취소 요청 영역을 숨긴다 |

### `POST /api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes`

승인된 참가자가 방장의 취소 요청에 동의하거나 반대한다. 한 번만 할 수 있고 바꿀 수 없다.

| 필드 | 타입 | 규칙 |
|---|---|---|
| `agree` | boolean | 필수. 동의면 `true`, 반대면 `false` |

방장을 뺀 승인된 참가자의 과반이 동의하면 그 자리에서 모임이 취소되고(`status`가 `CANCELED`), 승인을 기다리던 신청은 모두 거절된다. 과반이 반대하거나 모두 투표했는데 동수이면 요청이 거절되고 모임은 그대로다.

응답 204 (본문 없음). 내 표로 결과가 났을 수 있으니 모임 상세를 다시 불러온다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | `agree`가 없음 | 동의나 반대를 고르게 한다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 403 | `NOT_MEETING_PARTICIPANT` | 방장이거나, 승인된 참가자가 아님 | 투표 버튼을 승인된 참가자에게만 보여 준다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 404 | `CANCEL_REQUEST_NOT_FOUND` | 이 모임에 없는 취소 요청 | 모임 상세를 다시 불러온다 |
| 409 | `CANCEL_REQUEST_CLOSED` | 이미 결과가 났거나 시간이 다 된 요청 | `message`를 보여 주고 모임 상세를 다시 불러온다 |
| 409 | `ALREADY_VOTED` | 이미 투표함. 응답을 받지 못해 다시 보낸 경우도 이 오류다 | 투표한 것으로 보여 준다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 모임의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 다시 보낸다 |

### `POST /api/meetings/{meetingId}/participations`

모임에 참가를 신청한다. 요청 본문은 없다.

모임의 `joinType`이 `APPROVAL`이면 승인 대기(`REQUESTED`)로 남고 방장이 승인해야 참가가 확정된다. 승인 대기는 정원에 세지 않는다. `INSTANT`면 바로 참가(`APPROVED`)가 확정되고 `approvedCount`가 1 늘어난다. 어느 쪽인지는 응답의 `status`로 판단한다 (화면을 연 뒤 방장이 참가 방식을 바꿨을 수 있다).

응답 201:

```json
{"data": {"participationId": 51, "status": "REQUESTED"}}
```

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 409 | `HOST_CANNOT_APPLY` | 방장 본인 | 방장에게는 신청 버튼을 보여 주지 않는다 |
| 403 | `BANNED_MEMBER` | 영구 정지된 회원의 남은 토큰 | `message`를 보여 주고 로그아웃한다 |
| 403 | `MEMBER_RESTRICTED` | 참가 제한(7일·30일) 중 | `message`를 보여 준다 |
| 409 | `ALREADY_APPLIED` | 이미 승인 대기 중이거나 참가 중 | 모임 상세를 다시 불러온다 |
| 409 | `REAPPLY_REJECTED` | 이 모임에서 방장이 신청을 거절한 적이 있음 (신청 마감까지 승인받지 못해 자동으로 거절된 것은 막지 않는다) | `message`를 보여 준다. 이 모임에는 다시 신청할 수 없다 |
| 409 | `REAPPLY_CANCEL_LIMIT` | 이 모임 참가를 3번 취소함 | `message`를 보여 준다. 이 모임에는 다시 신청할 수 없다 |
| 409 | `MEETING_NOT_ACTIVE` | 종료·취소된 모임 | 모임 상세를 다시 불러온다 |
| 409 | `CANCEL_REQUEST_IN_PROGRESS` | 방장이 참가자에게 모임 취소 동의를 받는 중 | `message`를 보여 준다. 취소가 거절되면 다시 신청할 수 있다 |
| 409 | `MEETING_PLACE_HIDDEN` | 모임 장소가 원본 데이터에서 사라져 숨겨짐. 이미 들어온 신청과 참가는 그대로다 | `message`를 보여 준다 |
| 409 | `APPLICATION_CLOSED` | 신청 마감 시각이 지남 | 신청 버튼을 '신청 마감'으로 바꾼다 |
| 409 | `MEETING_FULL` | 정원이 참 (승인제 모임도 정원이 차면 신청을 받지 않는다) | 신청 버튼을 '마감'으로 바꾼다 |
| 403 | `PARTICIPATION_CONDITION_NOT_MET` | 성별·연령대 조건에 맞지 않음 (나이는 모임 날짜 기준 만 나이) | `message`를 보여 준다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 회원이나 같은 모임의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 다시 보낸다 |

### `POST /api/meetings/{meetingId}/participations/me/cancel`

내 신청이나 참가를 취소한다. 승인 대기 중인 신청과 승인된 참가에 모두 쓴다. 요청 본문은 없다. 한 모임에 내 신청은 하나뿐이라 신청 번호를 보내지 않는다.

승인된 참가를 취소하면 `approvedCount`가 1 줄고, 정원이 차 마감(`FULL`)이던 모임은 다시 모집중(`RECRUITING`)이 된다.

방장이 모임 취소 동의를 받는 중에도 참가를 취소할 수 있다. 나간 사람은 표와 대상 인원에서 빠지므로, 남은 참가자의 과반이 이미 동의했으면 모임이 바로 취소된다. 남은 참가자의 과반이 반대했거나 모두 투표했는데 동수이면 바로 거절된다. 모두 나가면 취소 요청은 거절로 끝나고 방장은 동의 없이 모임을 취소할 수 있다.

신청 마감(`cancelDeadlineAt`)부터 취소하면 늦은 취소로 기록된다. 최근 90일 늦은 취소 3번은 노쇼 1번으로 센다. 화면은 `applicationClosed`가 `true`이면 취소하기 전에 이 사실을 알리고 한 번 더 확인받는다.

응답 204 (본문 없음). 모임 상세와 내 모임을 다시 불러온다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 404 | `PARTICIPATION_NOT_FOUND` | 신청한 적이 없거나, 이미 취소했거나 거절됨 | 모임 상세를 다시 불러온다 |
| 409 | `HOST_CANNOT_CANCEL_PARTICIPATION` | 방장 본인 | 방장에게는 참가 취소 버튼을 보여 주지 않는다 |
| 409 | `MEETING_NOT_ACTIVE` | 종료·취소된 모임 | 모임 상세를 다시 불러온다 |
| 409 | `APPLICATION_CLOSED` | 승인받지 못한 채 신청 마감 시각이 지남 (자동으로 거절된다) | 취소 버튼을 숨기고 '승인되지 않음'으로 보여 준다. 내 모임에서도 빠졌으니 목록을 다시 불러온다 |
| 409 | `PARTICIPATION_CANCEL_CLOSED` | 집합 10분 전이 지남. 이때부터 오지 않으면 노쇼가 된다 | `message`를 보여 주고 취소 버튼을 숨긴다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 모임의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 다시 보낸다 |

### `GET /api/meetings/{meetingId}/applicants`

방장이 승인·거절을 정할 신청자 목록을 본다. 승인을 기다리는 신청만, 먼저 신청한 순으로 준다. 이미 승인·거절했거나 신청자가 취소한 신청은 나오지 않는다. 신청 마감이 지났거나 끝난 모임에도 승인 대기 신청이 남아 있으면 나오지만, 승인·거절하면 409이므로 그때는 버튼을 숨긴다.

| 쿼리 파라미터 | 타입 | 설명 |
|---|---|---|
| `page`, `size` | number | 선택. 공통 페이징 규칙 (1부터, 기본 20, 최대 100) |

응답 200:

```json
{
  "data": [
    {
      "participationId": 51,
      "memberId": 9,
      "nickname": "산책좋아",
      "admin": false,
      "profileImageUrl": null,
      "bio": "주말마다 걷습니다",
      "requestedAt": "2027-01-04T10:00:00"
    }
  ],
  "page": {"number": 1, "size": 20, "hasNext": false}
}
```

- `participationId`: 승인·거절 API에 넣는 값
- `nickname`: 탈퇴한 회원이면 `null`. 화면은 '탈퇴한 회원'으로 보여 준다 (신청 마감이 지난 신청에만 생긴다)
- `admin`: `true`면 닉네임 옆에 운영자 배지를 단다
- `profileImageUrl`, `bio`: 정하지 않았으면 `null`
- 승인·거절하면 그 신청이 목록에서 빠져 뒤의 신청이 앞 페이지로 당겨진다. 처리한 뒤에는 1페이지부터 다시 불러온다

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |
| 403 | `NOT_MEETING_HOST` | 방장이 아님 | 신청자 목록을 방장에게만 보여 준다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |

### `POST /api/meetings/{meetingId}/participations/{participationId}/approve`

방장이 승인 대기 중인 신청을 승인한다. 요청 본문은 없다.

성별·연령대 조건과 정원은 신청할 때가 아니라 지금 모임을 기준으로 검사한다. 마지막 자리를 채우면 모임의 `status`가 `FULL`이 된다. 신청 마감 시각이 지나면 승인할 수 없다 (남은 신청은 자동으로 거절된다). 참가 방식을 바로 입장으로 바꾼 모임에 남아 있는 승인 대기 신청도 이 API로 승인한다.

응답 204 (본문 없음). 신청자 목록과 모임 상세를 다시 불러온다. 정원·참가 조건·신청자 상태 때문에 승인하지 못해도 신청은 승인 대기로 남는다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 403 | `NOT_MEETING_HOST` | 방장이 아님 | 승인 버튼을 방장에게만 보여 준다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 404 | `PARTICIPATION_NOT_FOUND` | 없는 신청이거나 다른 모임의 신청 | 신청자 목록을 다시 불러온다 |
| 409 | `PARTICIPATION_NOT_PENDING` | 이미 승인·거절했거나 신청자가 취소함 | 신청자 목록을 다시 불러온다 |
| 409 | `MEETING_NOT_ACTIVE` | 종료·취소된 모임 | 모임 상세를 다시 불러온다 |
| 409 | `APPLICATION_CLOSED` | 신청 마감 시각이 지남 | 승인·거절 버튼을 숨긴다 |
| 409 | `CANCEL_REQUEST_IN_PROGRESS` | 모임 취소 동의를 받는 중 | `message`를 보여 주고 결과가 나올 때까지 승인 버튼을 숨긴다. 거절은 할 수 있다 |
| 409 | `APPLICANT_NOT_AVAILABLE` | 지금은 승인할 수 없는 신청자. 이유는 알려 주지 않는다 | `message`를 보여 준다. 나중에 승인할 수 있게 될 수 있고, 거절은 지금도 할 수 있다 |
| 409 | `APPLICANT_NOT_ELIGIBLE` | 신청한 뒤 바뀐 성별·연령대 조건에 신청자가 맞지 않음 | `message`를 보여 준다. 거절은 할 수 있다 |
| 409 | `MEETING_FULL` | 정원이 참 | `message`를 보여 준다. 정원을 늘리면 승인할 수 있다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 모임의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 다시 보낸다 |

### `POST /api/meetings/{meetingId}/participations/{participationId}/reject`

방장이 승인 대기 중인 신청을 거절한다. 요청 본문은 없다. 거절한 회원은 그 모임에 다시 신청할 수 없고 되돌리는 API가 없으므로, 화면에서 한 번 더 확인받는다. 이미 승인한 참가자는 거절할 수 없다.

응답 204 (본문 없음). 신청자 목록을 다시 불러온다.

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | 로그인하지 않았거나, 탈퇴한 회원의 남은 토큰 | 로그인 화면으로 |
| 403 | `NOT_MEETING_HOST` | 방장이 아님 | 거절 버튼을 방장에게만 보여 준다 |
| 404 | `MEETING_NOT_FOUND` | 없는 모임 | 이전 화면으로 돌아간다 |
| 404 | `PARTICIPATION_NOT_FOUND` | 없는 신청이거나 다른 모임의 신청 | 신청자 목록을 다시 불러온다 |
| 409 | `PARTICIPATION_NOT_PENDING` | 이미 승인·거절했거나 신청자가 취소함 | 신청자 목록을 다시 불러온다 |
| 409 | `MEETING_NOT_ACTIVE` | 종료·취소된 모임 | 모임 상세를 다시 불러온다 |
| 409 | `APPLICATION_CLOSED` | 신청 마감 시각이 지남 (남은 신청은 자동으로 거절된다) | 승인·거절 버튼을 숨긴다 |
| 409 | `REQUEST_IN_PROGRESS` | 같은 신청의 앞선 요청을 처리하느라 3초 안에 차례가 오지 않음 | 잠시 뒤 다시 보낸다 |

### `GET /api/me/meetings`

내가 개설하거나 참가한 모임을 준다. 승인된 모임과 승인을 기다리는 모임이 모두 나오고, 내가 취소했거나 거절된 신청은 나오지 않는다. 승인받지 못한 신청도 신청 마감 시각(`cancelDeadlineAt`)이 되면 바로 빠진다. 지도에서 사라진 모임(끝난 모임, 취소된 모임, 숨겨진 장소의 모임)도 나온다.

순서는 `phase`가 진행중 → 모집중 → 완료 → 취소다. 진행중·모집중은 집합 시각이 가까운 순, 완료·취소는 최근 순이다.

| `phase` | 화면 표시 | 기준 |
|---|---|---|
| `ONGOING` | 진행중 | 집합 시각이 됐고 아직 완료·취소되지 않음 |
| `UPCOMING` | 모집중 | 집합 시각 전. 정원이 찼거나(`status`가 `FULL`) 신청이 마감된(`applicationClosed`가 `true`) 모임도 들어가니, 이때는 '마감'을 함께 표시한다 |
| `COMPLETED` | 완료 | 방장이 종료했거나 집합 시각에서 48시간이 지남. 이때 `status`는 아직 `ENDED`가 아닐 수 있다 |
| `CANCELED` | 취소 | 취소된 모임 |

진행중·완료 여부는 `status`가 아니라 `phase`로 판단한다.

쿼리 파라미터:

| 이름 | 타입 | 규칙 |
|---|---|---|
| `phase` | string(반복) | 선택. 위 표의 값. 여러 개면 그중 하나에 맞는 모임. 없으면 전체 |
| `role` | string | 선택. `HOST`(내가 방장) 또는 `PARTICIPANT`(참가). 없으면 둘 다 |
| `categoryId`, `from`, `to` | number(반복), date, date | 선택. 아래 '지도'의 '필터 파라미터' 참고 |
| `page`, `size` | number | 선택. 공통 페이징 규칙 (1부터, 기본 20, 최대 100) |

```
GET /api/me/meetings?phase=ONGOING&phase=UPCOMING&role=PARTICIPANT
```

응답 200 (맞는 모임이 없으면 `data`가 빈 배열):

```json
{
  "data": [
    {
      "meetingId": 31,
      "title": "저녁 모임",
      "category": {"code": "FOOD", "name": "맛집"},
      "place": {"placeId": 12, "name": "을지로 골뱅이", "provinceName": "서울특별시", "districtName": "중구"},
      "meetAt": "2027-01-10T19:00:00",
      "capacity": 4,
      "approvedCount": 2,
      "status": "RECRUITING",
      "applicationClosed": false,
      "phase": "UPCOMING",
      "role": "PARTICIPANT",
      "participationStatus": "REQUESTED",
      "attendance": null
    }
  ],
  "page": {"number": 1, "size": 20, "hasNext": false}
}
```

- `phase`부터가 이 목록에만 있는 필드고, 나머지는 `GET /api/meetings`와 같다
- `role`: 이 모임에서 내 역할. `HOST`(방장) 또는 `PARTICIPANT`(참가자)
- `participationStatus`: `REQUESTED`면 '승인 대기'를 표시한다. `APPROVED`면 참가가 확정됐다. `role`이 `HOST`면 보지 않는다
- `attendance`: 내 출석 결과. `null`(판정 전), `ATTENDED`(출석), `NO_SHOW`(노쇼), `APPEALING`(이의 검토 중), `CORRECTED`(정정 출석), `HOST_ABSENT`(방장 불참). 출석 판정 기능이 나오기 전까지는 항상 `null`이다

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 종료일이 시작일보다 빠르거나 날짜가 범위 밖 (`fieldErrors`의 `period`) | `message`를 날짜 선택 옆에 보여 준다 |
| 400 | `INVALID_REQUEST` | `phase`나 `role`에 없는 값 | 보내는 값을 확인한다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |

### `GET /api/me/meetings/past`

내가 개설했거나 참가가 승인된 모임 중 완료·취소된 모임을 준다. 완료와 취소를 섞어 집합 시각이 최근인 순서다. 승인받지 못한 채 끝난 신청은 나오지 않는다.

쿼리 파라미터, 응답 형식, 오류는 `GET /api/me/meetings`와 같다. `phase`는 `COMPLETED`나 `CANCELED`만 온다. 필터로 `ONGOING`이나 `UPCOMING`만 고르면 빈 배열이다.

```
GET /api/me/meetings/past?phase=COMPLETED&from=2026-12-01&to=2026-12-31
```

## 비회원 모임 수

### `GET /api/meeting-counts`

시군구마다 지금 신청할 수 있는 모임 수와 카테고리별 내역을 준다. 로그인 없이 부를 수 있어 서비스 소개 화면에 쓴다. 전국을 한 번에 주므로 화면에 들어갈 때 한 번 받으면 된다. 파라미터는 없다.

모집중이면서 신청 마감 전인 모임만 센다. 로그인한 뒤 지도의 기본 보기('신청 가능만')와 같은 기준이다.

응답 200 (시군구 코드 순, 모임이 있는 시군구만):

```json
{"data": [{"districtCode": "11140", "provinceName": "서울특별시", "name": "중구", "meetingCount": 3, "categories": [{"code": "FOOD", "name": "맛집", "meetingCount": 2}, {"code": "SPORTS", "name": "운동", "meetingCount": 1}]}]}
```

- `districtCode`, `provinceName`, `name`: 시군구 묶음(`GET /api/map/regions`)과 같다
- `meetingCount`: 그 시군구의 모임 수. `categories`의 수를 모두 더한 값과 같다
- `categories`: 모임이 있는 카테고리만, 카테고리 목록(`GET /api/categories`)과 같은 순서로 온다. 목록에 있는데 여기 없는 카테고리는 0개다
- 장소, 일시, 위도·경도, 방장 정보는 로그인한 뒤에만 볼 수 있어 여기에는 없다
- 시군구 정보가 없는 장소의 모임은 빠진다

이 API만의 오류는 없다.

## 지도

지도에는 진행 중인 모임만 보인다. 취소·종료된 모임과 체크인 시간이 끝난 모임은 어떤 보기에서도 나오지 않는다.

보기 파라미터 `applicableOnly`(기본 `true`, '신청 가능만'):

- `true`: 모집중이면서 신청 마감 전인 모임만 센다
- `false`: 정원이 찬 모임과 신청 마감이 지난 모임도 센다. 화면은 이런 모임에 '마감'을 표시한다

필터 파라미터 `categoryId`, `from`, `to` (모두 선택. 보내지 않은 조건은 거르지 않는다):

- `categoryId`: 카테고리 번호(`GET /api/categories`의 `id`). 여러 개를 고르면 `categoryId=1&categoryId=2`처럼 반복해서 보내고, 그중 하나에 드는 모임이 나온다. `categoryId[]=1`처럼 이름에 대괄호를 붙이면 400 `INVALID_REQUEST`다
- `from`, `to`: 집합 날짜의 시작일과 종료일(`2027-01-08` 형식). 종료일에 모이는 모임도 들어간다. 하루만 보려면 둘을 같은 날로 보내고, 한쪽만 보내도 된다. 2000년부터 2099년까지 받는다

지도 핀, 장소의 모임 목록, 시군구·시도 묶음, 전체 모임 목록(`GET /api/meetings`)이 같은 파라미터를 받는다. 지도를 확대·축소하거나 핀을 눌러도 숫자가 맞도록 같은 값을 보낸다. 필터를 바꾸면 묶음도 다시 받는다. 내 모임과 지난 모임(`GET /api/me/meetings`, `GET /api/me/meetings/past`)도 같은 필터 파라미터를 받는다.

### `GET /api/map/places`

확대한 지도에서 보이는 영역 안의 핀을 준다. 영역은 위도·경도 폭이 각각 0.3도까지 받는다. 핀 하나는 장소 하나이고, 그 장소에서 보이는 모임 수가 붙는다. 같은 장소의 모임은 핀 하나로 묶인다.

쿼리 파라미터:

| 이름 | 타입 | 규칙 |
|---|---|---|
| `swLat`, `swLng` | number | 필수. 화면 남서쪽 꼭짓점의 위도(-90~90)·경도(-180~180) |
| `neLat`, `neLng` | number | 필수. 화면 북동쪽 꼭짓점의 위도·경도. 남서쪽보다 커야 한다 |
| `applicableOnly` | boolean | 선택, 기본 `true`. 위 '보기 파라미터' 참고 |
| `categoryId`, `from`, `to` | number(반복), date, date | 선택. 위 '필터 파라미터' 참고 |

```
GET /api/map/places?swLat=37.55&swLng=126.96&neLat=37.58&neLng=126.99
```

응답 200 (순서 없음):

```json
{"data": [{"placeId": 12, "name": "을지로 골뱅이", "latitude": 37.5665, "longitude": 126.978, "meetingCount": 2}]}
```

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 종료일이 시작일보다 빠르거나 날짜가 범위 밖 (`fieldErrors`의 `period`) | `message`를 날짜 선택 옆에 보여 준다 |
| 400 | `VALIDATION_FAILED` | 꼭짓점이 빠졌거나 범위 밖, 남서쪽이 북동쪽보다 크거나 같음 | 화면 버그. 지도에서 받은 영역을 그대로 보낸다 |
| 400 | `MAP_AREA_TOO_LARGE` | 영역의 위도 폭이나 경도 폭이 0.3도(서울시 크기 정도)를 넘음 | 이 축척부터는 시군구 묶음(`GET /api/map/regions`)으로 바꿔 그린다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |

### `GET /api/map/regions`

축소한 지도에서 쓰는 시군구 묶음을 준다. 시군구마다 이름, 보이는 모임 수, 묶음을 그릴 위치가 붙는다. 위치는 시군구마다 정해진 대표 위치라 모임이 바뀌어도 움직이지 않는다. 전국 시군구(256개)를 한 번에 주므로 영역을 보내지 않는다. 지도를 움직일 때마다 다시 부를 필요 없이, 축소 화면에 들어갈 때와 필터를 바꿀 때 받으면 된다.

장소 핀(`GET /api/map/places`)이 `MAP_AREA_TOO_LARGE`를 돌려주는 축척(위도나 경도 폭 0.3도 초과)부터 이 묶음으로 바꿔 그리고, 폭 1.5도부터는 시도 묶음(`GET /api/map/provinces`)으로 바꾼다. 묶음을 누르면 그 위치로 확대해 장소 핀을 받는다.

쿼리 파라미터:

| 이름 | 타입 | 규칙 |
|---|---|---|
| `applicableOnly` | boolean | 선택, 기본 `true`. 위 '보기 파라미터' 참고 |
| `categoryId`, `from`, `to` | number(반복), date, date | 선택. 위 '필터 파라미터' 참고 |

응답 200 (순서 없음, 모임이 있는 시군구만):

```json
{"data": [{"districtCode": "11140", "provinceName": "서울특별시", "name": "중구", "latitude": 37.5601444, "longitude": 126.9959719, "meetingCount": 3}]}
```

- `districtCode`: 시군구 코드(5자리). 구가 있는 시는 구 단위로 나뉜다 (수원시는 장안구·권선구·팔달구·영통구 4개)
- `provinceName`: 시도 이름
- `name`: 시도를 뺀 이름. 구가 있는 시는 `수원시 장안구`처럼 시 이름이 붙는다. 세종은 `세종특별자치시`
- `latitude`, `longitude`: 묶음을 그릴 위치. 시군구 경계 안의 고정된 점이다. 경계 자료가 아직 없는 새 구(인천 서해구·검단구, 화성시 만세·효행·병점·동탄구)는 그 구에서 모임이 있는 장소들의 평균 위치라 모임에 따라 조금 움직인다
- 시군구 정보가 없는 장소의 모임은 묶음에서 빠진다 (장소 핀에는 나온다)

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 종료일이 시작일보다 빠르거나 날짜가 범위 밖 (`fieldErrors`의 `period`) | `message`를 날짜 선택 옆에 보여 준다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |

### `GET /api/map/provinces`

넓게 축소한 지도에서 쓰는 시도 묶음을 준다. 시도마다 이름, 보이는 모임 수, 묶음을 그릴 고정된 위치가 붙는다. 전국 시도(16개)를 한 번에 주므로 영역을 보내지 않는다. `GET /api/map/regions`처럼 이 축척에 들어갈 때와 필터를 바꿀 때 받으면 된다.

지도 폭에 따라 화면이 부를 API를 고른다. 폭은 위도 폭과 경도 폭 중 큰 값이다.

| 지도 폭 | 보여 줄 것 |
|---|---|
| 0.3도까지 | 장소 핀 (`GET /api/map/places`) |
| 0.3도 초과, 1.5도 미만 | 시군구 묶음 (`GET /api/map/regions`) |
| 1.5도부터 | 시도 묶음 (`GET /api/map/provinces`) |

묶음을 누르면 그 위치로, 시군구 묶음이 보이는 폭 1도쯤까지 확대한다. 더 확대하면 강원처럼 넓은 시도는 시군구가 두어 개만 보인다.

쿼리 파라미터:

| 이름 | 타입 | 규칙 |
|---|---|---|
| `applicableOnly` | boolean | 선택, 기본 `true`. 위 '보기 파라미터' 참고 |
| `categoryId`, `from`, `to` | number(반복), date, date | 선택. 위 '필터 파라미터' 참고 |

응답 200 (순서 없음, 모임이 있는 시도만):

```json
{"data": [{"provinceCode": "11", "name": "서울특별시", "shortName": "서울", "latitude": 37.6434672, "longitude": 127.0111952, "meetingCount": 3}]}
```

- `provinceCode`: 시도 코드(2자리). 시군구 묶음의 `districtCode` 앞 2자리와 같다
- `shortName`: 지도 이름표에 쓰는 짧은 이름. 광주와 전남은 통합된 이름인 `전남광주` 하나다
- `latitude`, `longitude`: 묶음을 그릴 위치. 시도 안의 고정된 점이고, 이웃 시도와 덜 겹치게 골라 시도의 정중앙은 아니다
- 시군구 정보가 없는 장소의 모임은 여기서도 빠진다. 모임 수를 모두 더하면 시군구 묶음의 합계와 같다

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 종료일이 시작일보다 빠르거나 날짜가 범위 밖 (`fieldErrors`의 `period`) | `message`를 날짜 선택 옆에 보여 준다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |

### `GET /api/places`

모임을 열 장소를 찾는다. 지금 지도에 보이는 영역 안에서 이름에 검색어가 들어간 장소를 지도 중심에서 가까운 순으로 준다. 다른 지역의 장소를 찾으려면 지도를 그 지역으로 옮기고 다시 검색한다. 고른 장소의 `placeId`를 모임 개설(`POST /api/meetings`)에 보낸다.

쿼리 파라미터:

| 이름 | 타입 | 규칙 |
|---|---|---|
| `keyword` | string | 필수. 앞뒤 공백을 빼고 2~50자. 띄어 쓴 단어가 순서와 상관없이 모두 이름에 들어간 장소만 찾는다. 영어 대소문자는 가리지 않는다. 주소로는 찾지 않는다 |
| `swLat`, `swLng` | number | 필수. 화면 남서쪽 꼭짓점의 위도(-90~90)·경도(-180~180) |
| `neLat`, `neLng` | number | 필수. 화면 북동쪽 꼭짓점의 위도·경도. 남서쪽보다 커야 한다. 지도 핀과 달리 폭 제한은 없다. 세계가 보일 만큼 축소하면 지도 라이브러리가 범위를 넘는 값을 줄 수 있으니, 네 값 모두 위도는 -90~90, 경도는 -180~180으로 잘라서 보낸다 (그대로 보내면 400) |
| `page`, `size` | number | 선택. 공통 페이징 규칙 (1부터, 기본 20, 최대 100) |

```
GET /api/places?keyword=카페&swLat=37.55&swLng=126.96&neLat=37.58&neLng=126.99
```

`keyword`는 UTF-8로 URL 인코딩해서 보낸다 (`&`, `%` 같은 기호가 들어갈 수 있다).

응답 200 (찾은 장소가 없으면 `data`가 빈 배열):

```json
{
  "data": [
    {
      "placeId": 12,
      "name": "행복한카페",
      "roadAddress": "서울특별시 중구 세종대로 110",
      "jibunAddress": null,
      "latitude": 37.5665,
      "longitude": 126.978
    }
  ],
  "page": {"number": 1, "size": 20, "hasNext": false}
}
```

- `roadAddress`, `jibunAddress`: 도로명주소와 지번주소. 원본 데이터에 없으면 `null`

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 검색어가 2~50자가 아님, 꼭짓점이 빠졌거나 범위 밖, 남서쪽이 북동쪽보다 크거나 같음 | `fieldErrors`의 `keyword` 문장을 검색창 옆에 보여 준다. 좌표 오류는 화면 버그 |
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |

### `GET /api/places/{placeId}/meetings`

핀을 눌렀을 때 그 장소의 모임 목록을 준다. 지도 핀과 같은 보기 조건을 따르고, 집합 시각이 이른 순서다.

쿼리 파라미터:

| 이름 | 타입 | 규칙 |
|---|---|---|
| `applicableOnly` | boolean | 선택, 기본 `true`. 위 '보기 파라미터' 참고. 핀을 받을 때와 같은 값을 보낸다 |
| `categoryId`, `from`, `to` | number(반복), date, date | 선택. 위 '필터 파라미터' 참고. 핀을 받을 때와 같은 값을 보낸다 |
| `page`, `size` | number | 선택. 공통 페이징 규칙 (1부터, 기본 20, 최대 100) |

응답 200:

```json
{
  "data": [
    {
      "meetingId": 31,
      "title": "저녁 모임",
      "category": {"code": "FOOD", "name": "맛집"},
      "meetAt": "2027-01-10T19:00:00",
      "capacity": 4,
      "approvedCount": 2,
      "status": "RECRUITING",
      "applicationClosed": false
    }
  ],
  "page": {"number": 1, "size": 20, "hasNext": false}
}
```

- `capacity`: 방장 포함 정원. `null`이면 정원 제한 없음
- `approvedCount`: 승인된 인원 (방장 포함)
- `status`: `RECRUITING`(모집중) 또는 `FULL`(정원 참)
- `applicationClosed`: 서버 시각 기준으로 신청 마감 시각이 지났으면 `true`. 휴대폰 시계로 계산하지 말고 이 값으로 '신청 마감'을 표시한다. `status`가 `FULL`이거나 이 값이 `true`면 '마감'으로 보여 준다

| 상태 | code | 언제 | 화면에서 할 일 |
|---|---|---|---|
| 400 | `VALIDATION_FAILED` | 종료일이 시작일보다 빠르거나 날짜가 범위 밖 (`fieldErrors`의 `period`) | `message`를 날짜 선택 옆에 보여 준다 |
| 404 | `PLACE_NOT_FOUND` | 없는 장소이거나, 원본 데이터에서 사라져 숨긴 장소 | 핀 목록을 다시 불러온다 |
| 401 | `UNAUTHORIZED` | 로그인하지 않음 | 로그인 화면으로 |
