package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.application.ParticipationApplyService;
import com.mapmeet.api.domain.meeting.application.ParticipationDecisionService;
import com.mapmeet.api.global.response.ApiResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 참가 신청과 방장의 결정 */
@RestController
@RequiredArgsConstructor
public class ParticipationController {

	private final ParticipationApplyService participationApplyService;

	private final ParticipationDecisionService participationDecisionService;

	/** 참가 신청. 본문은 없다 */
	@PostMapping("/api/meetings/{meetingId}/participations")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ParticipationResponse> apply(@AuthenticationPrincipal Long memberId,
			@PathVariable long meetingId) {
		return ApiResponse.of(ParticipationResponse.from(this.participationApplyService.apply(memberId, meetingId)));
	}

	/** 방장이 승인 대기 신청을 승인한다 */
	@PostMapping("/api/meetings/{meetingId}/participations/{participationId}/approve")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void approve(@AuthenticationPrincipal Long memberId, @PathVariable long meetingId,
			@PathVariable long participationId) {
		this.participationDecisionService.approve(memberId, meetingId, participationId);
	}

	/** 방장이 승인 대기 신청을 거절한다 */
	@PostMapping("/api/meetings/{meetingId}/participations/{participationId}/reject")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void reject(@AuthenticationPrincipal Long memberId, @PathVariable long meetingId,
			@PathVariable long participationId) {
		this.participationDecisionService.reject(memberId, meetingId, participationId);
	}

}
