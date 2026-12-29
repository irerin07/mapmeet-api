package com.mapmeet.api.domain.member.application;

import java.util.UUID;

import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.repository.MemberRepository;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 비밀번호를 확인한 회원에게 토큰을 발급한다. 비밀번호 비교는 {@code LoginService}가 이 트랜잭션 밖에서 먼저 끝낸다 */
@Service
@RequiredArgsConstructor
public class LoginTokenService {

	private final MemberRepository memberRepository;

	private final MemberLock memberLock;

	private final TokenIssuer tokenIssuer;

	/** checkedPasswordHash는 로그인이 비교한 해시다. 그사이 비밀번호가 바뀌거나 탈퇴했으면 401 */
	@Transactional
	public IssuedTokens issue(long memberId, String checkedPasswordHash) {
		Member member = this.memberRepository.findById(memberId)
			.orElseThrow(() -> new ApiException(ErrorCode.INVALID_CREDENTIALS));

		// 비밀번호를 비교하는 사이 재설정이 끝났으면 옛 비밀번호로 한 로그인이다. 토큰을 저장하면 모든 기기 로그아웃 뒤에도 남는다.
		// 회원을 바꾸지 않으므로 토큰을 저장할 때까지 그대로이기만 하면 된다
		this.memberLock.lockLatestShared(member);
		if (!checkedPasswordHash.equals(member.getPasswordHash())) {
			throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
		}

		if (member.isBanned()) {
			throw new ApiException(ErrorCode.BANNED_MEMBER);
		}

		return this.tokenIssuer.issue(member, UUID.randomUUID().toString());
	}

}
