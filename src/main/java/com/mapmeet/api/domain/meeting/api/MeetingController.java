package com.mapmeet.api.domain.meeting.api;

import java.util.Locale;
import java.util.regex.Pattern;

import com.mapmeet.api.domain.meeting.application.MeetingCreateService;
import com.mapmeet.api.domain.meeting.application.MeetingQueryService;
import com.mapmeet.api.global.error.ApiException;
import com.mapmeet.api.global.error.ErrorCode;
import com.mapmeet.api.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MeetingController {

	private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

	private static final Pattern UUID_PATTERN = Pattern
		.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

	private final MeetingCreateService meetingCreateService;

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

	/** 모임 상세. 취소·종료된 모임도 볼 수 있다 */
	@GetMapping("/api/meetings/{meetingId}")
	public ApiResponse<MeetingDetailResponse> detail(@PathVariable long meetingId) {
		return ApiResponse.of(MeetingDetailResponse.from(this.meetingQueryService.getDetail(meetingId)));
	}

	/** 화면이 개설 화면마다 만드는 UUID(하이픈 포함 36자). 대소문자만 다른 키는 같은 키로 보도록 소문자로 맞춘다 */
	private static String normalizeIdempotencyKey(String key) {
		if (key == null || !UUID_PATTERN.matcher(key).matches()) {
			throw new ApiException(ErrorCode.INVALID_IDEMPOTENCY_KEY);
		}

		return key.toLowerCase(Locale.ROOT);
	}

}
