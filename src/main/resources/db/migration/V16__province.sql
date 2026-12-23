-- 지도를 넓게 축소했을 때 쓰는 시도 묶음의 시도 표 (2026-12-23 사용자 결정)
-- 전국이 보이면 시군구 묶음 약 250개가 겹쳐 읽을 수 없어, 위도나 경도 폭 1.5도부터는 시도로 묶는다.
--
-- code는 시군구 코드(법정동코드)의 앞 2자리다. 시군구와는 left(district.code, 2)로 잇는다.
-- 대표 위치는 시도마다 시군구 하나를 골라 그 대표 위치(V13, 국토지리정보원 국가기본도 시군구구역경계, CC BY)를 그대로 쓴다.
-- 그래서 항상 그 시도 안에 찍힌다. 시군구는 전국을 볼 때 이웃 시도의 이름표와 덜 겹치는 곳으로 골랐다.

CREATE TABLE province (
    code       CHAR(2)     NOT NULL COMMENT '시군구 코드 앞 2자리',
    name       VARCHAR(20) NOT NULL COMMENT '시도 이름 (예: 서울특별시). district.province_name과 같다',
    short_name VARCHAR(10) NOT NULL COMMENT '지도 이름표에 쓰는 짧은 이름 (예: 서울)',
    latitude   DOUBLE      NOT NULL COMMENT '대표 위치 위도',
    longitude  DOUBLE      NOT NULL COMMENT '대표 위치 경도',
    PRIMARY KEY (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO province (code, name, short_name, latitude, longitude)
SELECT left(d.code, 2), d.province_name, v.short_name, d.latitude, d.longitude
FROM district d
JOIN (VALUES
    ROW('11305', '서울'),     -- 강북구
    ROW('12760', '전남광주'), -- 화순군
    ROW('26230', '부산'),     -- 부산진구
    ROW('27110', '대구'),     -- 중구
    ROW('28185', '인천'),     -- 연수구
    ROW('30140', '대전'),     -- 중구
    ROW('31710', '울산'),     -- 울주군
    ROW('36110', '세종'),     -- 세종특별자치시
    ROW('41500', '경기'),     -- 이천시
    ROW('43760', '충북'),     -- 괴산군
    ROW('44800', '충남'),     -- 홍성군
    ROW('47170', '경북'),     -- 안동시
    ROW('48720', '경남'),     -- 의령군
    ROW('50110', '제주'),     -- 제주시
    ROW('51760', '강원'),     -- 평창군
    ROW('52111', '전북')      -- 전주시 완산구
) AS v(district_code, short_name) ON v.district_code = d.code;
