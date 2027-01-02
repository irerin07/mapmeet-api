package com.mapmeet.api.domain.member.domain;

import java.time.LocalDateTime;
import java.util.Optional;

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
 * 탈퇴 후 재가입 제한. 회원 행과 FK로 잇지 않고 CI 해시만으로 막는다. 탈퇴할 때 만들고, 기간이 지나면 주기 작업이 지운다
 */
@Entity
@Table(name = "rejoin_restriction")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RejoinRestriction extends BaseCreatedEntity {

	/** 영구 정지된 회원은 탈퇴하고 몇 년 뒤에 다시 가입할 수 있는지 */
	private static final int BANNED_YEARS = 5;

	/** 참가 제한을 받은 적이 있는 회원은 탈퇴하고 몇 년 뒤에 다시 가입할 수 있는지 */
	private static final int SANCTIONED_YEARS = 1;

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

	private RejoinRestriction(String ciHash, RejoinRestrictionReason reason, LocalDateTime expiresAt) {
		this.ciHash = ciHash;
		this.reason = reason;
		this.expiresAt = expiresAt;
	}

	/**
	 * 탈퇴하는 회원의 재가입을 막을 제한. 막을 이유가 없으면 비어 있고, 그러면 CI도 남지 않는다. {@link Member#withdraw}가 CI를
	 * 비우기 전에 부른다
	 * @param sanctioned 7일·30일 참가 제한을 받은 적이 있는지 (취소된 제한은 빼고)
	 */
	public static Optional<RejoinRestriction> onWithdrawal(Member member, boolean sanctioned, LocalDateTime now) {
		if (member.isBanned()) {
			return Optional.of(new RejoinRestriction(member.getCiHash(), RejoinRestrictionReason.BANNED,
					now.plusYears(BANNED_YEARS)));
		}

		if (sanctioned) {
			return Optional.of(new RejoinRestriction(member.getCiHash(), RejoinRestrictionReason.SANCTIONED,
					now.plusYears(SANCTIONED_YEARS)));
		}

		if (member.isCreateRestrictedAt(now)) {
			return Optional.of(new RejoinRestriction(member.getCiHash(), RejoinRestrictionReason.CREATE_RESTRICTED,
					member.getCreateRestrictedUntil()));
		}

		return Optional.empty();
	}

}
