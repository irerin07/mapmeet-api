package com.mapmeet.api.domain.meeting.api;

import java.util.List;

import com.mapmeet.api.domain.meeting.application.ApplicantQueryService;
import com.mapmeet.api.domain.meeting.application.ParticipationApplyService;
import com.mapmeet.api.domain.meeting.application.ParticipationCancelService;
import com.mapmeet.api.domain.meeting.application.ParticipationDecisionService;
import com.mapmeet.api.global.paging.Paging;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 참가 신청과 방장의 결정 */
@RestController
@RequiredArgsConstructor
public class ParticipationController {

	private final ParticipationApplyService participationApplyService;

	private final ParticipationCancelService participationCancelService;

	private final ParticipationDecisionService participationDecisionService;

	private final ApplicantQueryService applicantQueryService;

	/** 참가 신청. 본문은 없다 */
	@PostMapping("/api/meetings/{meetingId}/participations")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ParticipationResponse> apply(@AuthenticationPrincipal Long memberId,
			@PathVariable long meetingId) {
		return ApiResponse.of(ParticipationResponse.from(this.participationApplyService.apply(memberId, meetingId)));
	}

	/** 내 신청이나 참가를 취소한다. 진행 중인 신청은 한 모임에 하나라 신청 번호를 받지 않는다 */
	@PostMapping("/api/meetings/{meetingId}/participations/me/cancel")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void cancel(@AuthenticationPrincipal Long memberId, @PathVariable long meetingId) {
		this.participationCancelService.cancel(memberId, meetingId);
	}

	/** 방장이 보는 승인 대기 신청자. 먼저 신청한 순 */
	@GetMapping("/api/meetings/{meetingId}/applicants")
	public ApiResponse<List<ApplicantResponse>> applicants(@AuthenticationPrincipal Long memberId,
			@PathVariable long meetingId,
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size) {
		return ApiResponse.paged(this.applicantQueryService.findApplicants(memberId, meetingId, page, size)
			.map(ApplicantResponse::from));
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
