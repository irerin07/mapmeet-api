package com.mapmeet.api.domain.meeting.api;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import com.mapmeet.api.domain.meeting.application.MeetingCancelService;
import com.mapmeet.api.domain.meeting.application.MeetingCreateService;
import com.mapmeet.api.domain.meeting.application.MeetingEditService;
import com.mapmeet.api.domain.meeting.application.MeetingEndService;
import com.mapmeet.api.domain.meeting.application.MeetingQueryService;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.paging.Paging;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MeetingController {

	private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

	private static final Pattern UUID_PATTERN = Pattern
		.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

	private final MeetingCreateService meetingCreateService;

	private final MeetingEditService meetingEditService;

	private final MeetingEndService meetingEndService;

	private final MeetingCancelService meetingCancelService;

	private final MeetingQueryService meetingQueryService;

	/** 모임 개설. 로그인한 회원이 방장이 된다 */
	@PostMapping("/api/meetings")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<MeetingCreateResponse> create(@AuthenticationPrincipal Long memberId,
			@RequestHeader(name = IDEMPOTENCY_KEY_HEADER, required = false) String idempotencyKey,
			@Valid @RequestBody MeetingCreateRequest request) {
		String createRequestKey = normalizeIdempotencyKey(idempotencyKey);
		long meetingId = this.meetingCreateService.create(request.toCommand(memberId, createRequestKey));

		return ApiResponse.of(new MeetingCreateResponse(meetingId));
	}

	/** 지도 대신 보는 전체 모임 목록. 지도와 같은 보기·필터를 받고, 전국을 집합 시각이 가까운 순으로 준다 */
	@GetMapping("/api/meetings")
	public ApiResponse<List<MeetingListResponse>> list(@Valid @ModelAttribute MeetingFilterRequest filter,
			@RequestParam(defaultValue = Paging.DEFAULT_PAGE) @Min(value = Paging.FIRST_PAGE,
					message = Paging.PAGE_MESSAGE) int page,
			@RequestParam(defaultValue = Paging.DEFAULT_SIZE) @Min(value = 1, message = Paging.SIZE_MESSAGE) @Max(
					value = Paging.MAX_SIZE, message = Paging.SIZE_MESSAGE) int size) {
		return ApiResponse
			.paged(this.meetingQueryService.findMeetings(filter.toFilter(), page, size).map(MeetingListResponse::from));
	}

	/** 모임 상세. 취소·종료된 모임도 볼 수 있다 */
	@GetMapping("/api/meetings/{meetingId}")
	public ApiResponse<MeetingDetailResponse> detail(@PathVariable long meetingId) {
		return ApiResponse.of(MeetingDetailResponse.from(this.meetingQueryService.getDetail(meetingId)));
	}

	/** 모임 수정. 방장이 바꾸지 않는 항목까지 모두 보낸다 (정원의 null이 '제한 없음'이라 일부만 보내면 구분할 수 없다) */
	@PutMapping("/api/meetings/{meetingId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void edit(@AuthenticationPrincipal Long memberId, @PathVariable long meetingId,
			@Valid @RequestBody MeetingCreateRequest request) {
		this.meetingEditService.edit(request.toEditCommand(memberId, meetingId));
	}

	/** 방장이 모임을 종료한다. 본문은 없다 */
	@PostMapping("/api/meetings/{meetingId}/end")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void end(@AuthenticationPrincipal Long memberId, @PathVariable long meetingId) {
		this.meetingEndService.end(memberId, meetingId);
	}

	/** 방장이 모임을 취소한다. 본문은 없다 */
	@PostMapping("/api/meetings/{meetingId}/cancel")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void cancel(@AuthenticationPrincipal Long memberId, @PathVariable long meetingId) {
		this.meetingCancelService.cancel(memberId, meetingId);
	}

	/** 화면이 개설 화면마다 만드는 UUID(하이픈 포함 36자). 대소문자만 다른 키는 같은 키로 보도록 소문자로 맞춘다 */
	private static String normalizeIdempotencyKey(String key) {
		if (key == null || !UUID_PATTERN.matcher(key).matches()) {
			throw new ApiException(ErrorCode.INVALID_IDEMPOTENCY_KEY);
		}

		return key.toLowerCase(Locale.ROOT);
	}

}
