package com.mapmeet.api.domain.meeting.api;

import com.mapmeet.api.domain.meeting.application.MeetingCreateService;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MeetingController {

	private final MeetingCreateService meetingCreateService;

	/** 모임 개설. 로그인한 회원이 방장이 된다 */
	@PostMapping("/api/meetings")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<MeetingCreateResponse> create(@AuthenticationPrincipal Long memberId,
			@Valid @RequestBody MeetingCreateRequest request) {
		return ApiResponse.of(new MeetingCreateResponse(this.meetingCreateService.create(request.toCommand(memberId))));
	}

}
