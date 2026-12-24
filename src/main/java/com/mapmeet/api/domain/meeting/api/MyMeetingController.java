package com.mapmeet.api.domain.meeting.api;

import java.util.List;

import com.mapmeet.api.domain.meeting.application.MyMeetingQueryService;
import com.mapmeet.api.global.paging.Paging;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 로그인한 회원이 개설하거나 참가한 모임. 출석 결과가 들어 있어 본인 것만 준다 */
@RestController
@RequiredArgsConstructor
public class MyMeetingController {

	private final MyMeetingQueryService myMeetingQueryService;

	/** 내 모임. 진행중·모집중·완료·취소 순 */
	@GetMapping("/api/me/meetings")
	public ApiResponse<List<MyMeetingResponse>> myMeetings(@AuthenticationPrincipal Long memberId,
			@Valid @ModelAttribute MyMeetingFilterRequest filter,
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size) {
		return ApiResponse.paged(this.myMeetingQueryService.findMyMeetings(memberId, filter.toFilter(), page, size)
			.map(MyMeetingResponse::from));
	}

	/** 지난 모임. 완료·취소된 모임을 최근 순으로 */
	@GetMapping("/api/me/meetings/past")
	public ApiResponse<List<MyMeetingResponse>> pastMeetings(@AuthenticationPrincipal Long memberId,
			@Valid @ModelAttribute MyMeetingFilterRequest filter,
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size) {
		return ApiResponse.paged(this.myMeetingQueryService.findPastMeetings(memberId, filter.toFilter(), page, size)
			.map(MyMeetingResponse::from));
	}

}
