package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.application.CancelRequestQueryService;
import com.mapmeet.api.domain.meeting.application.CancelRequestService;
import com.mapmeet.api.domain.meeting.application.CancelVoteService;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 참가자가 있는 모임을 동의를 받아 취소한다 */
@RestController
@RequiredArgsConstructor
public class CancelRequestController {

	private final CancelRequestService cancelRequestService;

	private final CancelRequestQueryService cancelRequestQueryService;

	private final CancelVoteService cancelVoteService;

	/** 방장이 참가자에게 취소 동의를 구한다 */
	@PostMapping("/api/meetings/{meetingId}/cancel-requests")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<CancelRequestCreateResponse> request(@AuthenticationPrincipal Long memberId,
			@PathVariable long meetingId, @Valid @RequestBody CancelRequestCreateRequest request) {
		long cancelRequestId = this.cancelRequestService.request(memberId, meetingId, request.reason());

		return ApiResponse.of(new CancelRequestCreateResponse(cancelRequestId));
	}

	/** 방장과 참가자가 마지막 취소 요청의 사유와 결과를 본다 */
	@GetMapping("/api/meetings/{meetingId}/cancel-requests/latest")
	public ApiResponse<CancelRequestResponse> latest(@AuthenticationPrincipal Long memberId,
			@PathVariable long meetingId) {
		return ApiResponse
			.of(CancelRequestResponse.from(this.cancelRequestQueryService.findLatest(memberId, meetingId)));
	}

	/** 참가자가 취소 요청에 동의하거나 반대한다. 과반이 정해지면 그 자리에서 결과가 난다 */
	@PostMapping("/api/meetings/{meetingId}/cancel-requests/{cancelRequestId}/votes")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void vote(@AuthenticationPrincipal Long memberId, @PathVariable long meetingId,
			@PathVariable long cancelRequestId, @Valid @RequestBody CancelVoteRequest request) {
		this.cancelVoteService.vote(memberId, meetingId, cancelRequestId, request.agree());
	}

}
