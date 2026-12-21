-- 시군구 표·칸 이름을 영어로 (2026-12-21 사용자 결정)
-- 다른 표·칸은 모두 영어인데 시군구만 로마자(sigungu, sido)라 읽기 어렵다. 시군구 = district, 시도 = province.
-- 데이터는 그대로 두고 이름만 바꾼다. 이름 바꾸기는 표를 다시 만들지 않으므로 행이 많아도 바로 끝난다.

RENAME TABLE sigungu TO district;

ALTER TABLE district
    RENAME COLUMN sido_name TO province_name;

ALTER TABLE place
    RENAME COLUMN sigungu_code TO district_code,
    RENAME INDEX idx_place_sigungu TO idx_place_district;
