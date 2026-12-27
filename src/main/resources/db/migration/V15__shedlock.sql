-- 주기 작업이 서버 여러 대에서 동시에 돌지 않게 하는 잠금 표 (ShedLock, 로드맵 5번). 작업 이름마다 한 행.
-- 이 표의 시각은 다른 표와 달리 UTC다. 서버마다 시계가 달라도 어긋나지 않게 ShedLock이 DB의 UTC 시각으로 채운다.
-- 행을 직접 지우지 않는다. ShedLock은 만든 행을 기억해 두어, 행이 사라지면 앱을 다시 띄울 때까지 그 작업이 돌지 않는다.
CREATE TABLE shedlock (
    name       VARCHAR(64)  NOT NULL COMMENT '작업 이름',
    lock_until DATETIME(3)  NOT NULL COMMENT '이 시각(UTC)까지 다른 서버가 실행하지 못한다',
    locked_at  DATETIME(3)  NOT NULL COMMENT '잠금을 얻은 시각(UTC)',
    locked_by  VARCHAR(255) NOT NULL COMMENT '잠금을 얻은 서버 이름',
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
