package com.mapmeet.api.domain.meeting.repository;

import java.util.Optional;

import com.mapmeet.api.domain.meeting.domain.CancelVote;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CancelVoteRepository extends JpaRepository<CancelVote, Long> {

	/** 한 요청에 한 사람이 낸 표. 많아야 1개다 (uk_cancel_vote) */
	Optional<CancelVote> findByCancelRequestIdAndMemberId(long cancelRequestId, long memberId);

}
