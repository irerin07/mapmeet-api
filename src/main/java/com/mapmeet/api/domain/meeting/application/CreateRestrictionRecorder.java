package com.mapmeet.api.domain.meeting.application;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;

/**
 * 동의 취소가 잦아 내린 7일 개설 제한을 제재로 남긴다. {@link LateCancelRecorder}처럼 도메인이 서로 돌아가며 참조하지 않게 모임은
 * 필요한 일만 정하고 제재 도메인이 구현한다. 부르는 쪽 트랜잭션에 참여한다
 */
public interface CreateRestrictionRecorder {

	void recordCreateRestriction(Member host, LocalDateTime startsAt, LocalDateTime endsAt);

}
