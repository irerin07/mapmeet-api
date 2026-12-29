package com.mapmeet.api.domain.member.application;

import java.time.Clock;
import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.domain.member.repository.RefreshTokenRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 새 비밀번호를 저장하고 모든 기기에서 로그아웃시킨다. 비밀번호 비교와 해시 계산은 {@code PasswordResetService}가 이 트랜잭션 밖에서
 * 먼저 끝낸다
 */
@Service
@RequiredArgsConstructor
public class PasswordChangeService {

	private final Clock clock;

	private final MemberRepository memberRepository;

	private final RefreshTokenRepository refreshTokenRepository;

	/**
	 * checkedPasswordHash는 재설정이 비교한 해시다. 그사이 탈퇴했으면 404, 영구 정지됐으면 403, 다른 재설정이 끝났으면 409
	 */
	@Transactional
	public void change(long memberId, String checkedPasswordHash, String newPasswordHash) {
		int changed = this.memberRepository.changePasswordIfUnchanged(memberId, checkedPasswordHash, newPasswordHash,
				LocalDateTime.now(this.clock));
		if (changed == 0) {
			throw changedMeanwhile(memberId);
		}

		this.refreshTokenRepository.deleteByMemberId(memberId);
	}

	private ApiException changedMeanwhile(long memberId) {
		Member member = this.memberRepository.findById(memberId).orElseThrow();
		if (member.isWithdrawn()) {
			return new ApiException(ErrorCode.MEMBER_NOT_FOUND);
		}

		return new ApiException(member.isBanned() ? ErrorCode.BANNED_MEMBER : ErrorCode.REQUEST_IN_PROGRESS);
	}

}
