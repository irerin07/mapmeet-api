package com.mapmeet.api.domain.member.domain;

import java.time.LocalDateTime;

import com.mapmeet.api.global.common.BaseCreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * JWT 리프레시 토큰. 원문 대신 SHA-256 해시를 저장한다. 재발급할 때마다 같은 로그인 묶음(familyId)에 새 토큰을 만들고 옛 토큰은 사용
 * 시각(usedAt)을 남긴다. 이미 쓴 토큰이 다시 오면 탈취로 보고 묶음 전체를 무효로 한다.
 */
@Entity
@Table(name = "refresh_token")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken extends BaseCreatedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Column(name = "token_hash", nullable = false, length = 64, columnDefinition = "char(64)")
	private String tokenHash;

	/** 로그인 한 번에서 이어지는 토큰들의 묶음 (UUID). 로그아웃·재사용 감지 때 묶음 단위로 지운다 */
	@Column(name = "family_id", nullable = false, length = 36, columnDefinition = "char(36)")
	private String familyId;

	@Column(name = "expires_at", nullable = false)
	private LocalDateTime expiresAt;

	/**
	 * 재발급에 쓴 시각. 비어 있으면 아직 쓰지 않은 토큰. 동시 재발급을 막기 위해 엔티티로 바꾸지 않고
	 * RefreshTokenRepository.markUsedIfUnused(조건부 UPDATE)로만 채운다
	 */
	@Column(name = "used_at")
	private LocalDateTime usedAt;

	public RefreshToken(Member member, String tokenHash, String familyId, LocalDateTime expiresAt) {
		this.member = member;
		this.tokenHash = tokenHash;
		this.familyId = familyId;
		this.expiresAt = expiresAt;
	}

	/** 만료 시각부터는 쓸 수 없다 */
	public boolean isExpiredAt(LocalDateTime now) {
		return !now.isBefore(this.expiresAt);
	}

}
