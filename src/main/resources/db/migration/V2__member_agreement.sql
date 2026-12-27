-- 가입 동의 기록. 동의한 항목마다 한 행 (동의하지 않은 선택 항목은 행이 없다).
-- 약관이 바뀌면 version이 달라지므로 같은 회원·항목에 여러 버전이 쌓일 수 있다.
-- 회원 행은 탈퇴·파기 후에도 남으므로(개인정보만 비움) 동의 기록도 근거로 남긴다.
CREATE TABLE member_agreement (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    member_id   BIGINT       NOT NULL,
    type        ENUM('TERMS_OF_SERVICE','PRIVACY_COLLECTION','CI_RETENTION','LOCATION_SERVICE','MARKETING') NOT NULL,
    version     VARCHAR(20)  NOT NULL,
    agreed_at   DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_agreement (member_id, type, version),
    CONSTRAINT fk_member_agreement_member FOREIGN KEY (member_id) REFERENCES member (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
