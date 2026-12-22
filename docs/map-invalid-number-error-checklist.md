# 지도 좌표에 숫자가 아닌 값이 오면 다른 API와 같은 오류를 준다

- [x] C1. [API] `GET /api/map/places?swLat=abc`는 400 `INVALID_REQUEST`이고 `fieldErrors`가 없다 (지금은 영어 변환 오류가 담긴 `VALIDATION_FAILED`)
