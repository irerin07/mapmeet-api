package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.application.CancelRequestService;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

	/** 방장이 참가자에게 취소 동의를 구한다 */
	@PostMapping("/api/meetings/{meetingId}/cancel-requests")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<CancelRequestCreateResponse> request(@AuthenticationPrincipal Long memberId,
			@PathVariable long meetingId, @Valid @RequestBody CancelRequestCreateRequest request) {
		long cancelRequestId = this.cancelRequestService.request(memberId, meetingId, request.reason());

		return ApiResponse.of(new CancelRequestCreateResponse(cancelRequestId));
	}

}
