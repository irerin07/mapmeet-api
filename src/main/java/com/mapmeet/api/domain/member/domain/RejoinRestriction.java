package com.mapmeet.api.domain.member.domain;

import java.time.LocalDateTime;

import com.mapmeet.api.global.common.BaseCreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 탈퇴 후 재가입 제한. 회원 행과 FK로 잇지 않고 CI 해시만으로 막는다. 행은 withdraw_member 프로시저가 만들고, 기간이 지나면 배치가
 * 지운다.
 */
@Entity
@Table(name = "rejoin_restriction")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RejoinRestriction extends BaseCreatedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "ci_hash", nullable = false, length = 64, columnDefinition = "char(64)")
	private String ciHash;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('SANCTIONED','BANNED','CREATE_RESTRICTED')")
	private RejoinRestrictionReason reason;

	@Column(name = "expires_at", nullable = false)
	private LocalDateTime expiresAt;

}
