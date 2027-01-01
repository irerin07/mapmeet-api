package com.mapmeet.api.domain.meeting.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 방장의 취소 요청. 사유는 참가자에게 그대로 보인다 */
public record CancelRequestCreateRequest(@NotBlank @Size(max = 500, message = "취소 사유는 500자까지 입력해 주세요.") String reason) {

}
