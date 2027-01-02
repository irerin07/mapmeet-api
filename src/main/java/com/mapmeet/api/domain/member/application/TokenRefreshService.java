package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.security.RefreshTokenGenerator;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 리프레시 토큰 재발급(회전). 받은 토큰은 사용됨으로 표시하고, 같은 로그인 묶음에 새 토큰을 발급한다.
 * <ul>
 * <li>이미 쓴 토큰이 다시 오면 탈취로 보고 그 묶음의 토큰을 모두 지운다 (정상 사용자와 공격자 모두 다시 로그인해야 한다). 이 삭제는 401을 던져도
 * 남아야 하므로 ApiException으로 롤백하지 않는다.</li>
 * <li>로그인 뒤 영구 정지된 회원에게는 재발급하지 않는다. 탈퇴 회원의 토큰은 탈퇴할 때 {@code MemberWithdrawer}가 지운다.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class TokenRefreshService {

	private final Clock clock;

	private final RefreshTokenGenerator refreshTokenGenerator;

	private final RefreshTokenRepository refreshTokenRepository;

	private final MemberLock memberLock;

	private final TokenIssuer tokenIssuer;

	@Transactional(noRollbackFor = ApiException.class)
	public IssuedTokens refresh(String refreshToken) {
		LocalDateTime now = LocalDateTime.now(this.clock);

		RefreshToken stored = this.refreshTokenRepository.findByTokenHash(this.refreshTokenGenerator.hash(refreshToken))
			.orElseThrow(() -> new ApiException(ErrorCode.INVALID_REFRESH_TOKEN));

		// 토큰을 바꾸거나 지우기 전에 회원부터 잠근다. 비밀번호 재설정·탈퇴와 같은 회원 → 토큰 순이어야 교착이 나지 않는다
		this.memberLock.lockLatest(stored.getMember());
		if (stored.getUsedAt() != null) {
			throw revokeFamily(stored);
		}

		if (stored.isExpiredAt(now)) {
			throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
		}

		if (stored.getMember().isBanned()) {
			throw new ApiException(ErrorCode.BANNED_MEMBER);
		}

		if (this.refreshTokenRepository.markUsedIfUnused(stored.getId(), now) == 0) {
			throw revokeFamily(stored);
		}

		return this.tokenIssuer.issue(stored.getMember(), stored.getFamilyId());
	}

	private ApiException revokeFamily(RefreshToken reused) {
		this.refreshTokenRepository.deleteByFamilyId(reused.getFamilyId());

		return new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
	}

}
