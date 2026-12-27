package com.mapmeet.api.domain.meeting.application;

import com.mapmeet.api.domain.meeting.domain.Participation;

/**
 * 늦은 취소를 위반으로 남긴다. 제재 도메인이 참가를 참조하므로 모임이 제재를 부르면 서로 돌아가며 참조한다. 그래서 모임은 필요한 일만 정하고 제재 도메인이
 * 구현한다. 부르는 쪽 트랜잭션에 참여해 취소와 함께 저장되거나 함께 취소된다
 */
public interface LateCancelRecorder {

	/** 이미 취소한 참가를 넘긴다. 위반 시각은 취소한 시각이다 */
	void recordLateCancel(Participation participation);

}
