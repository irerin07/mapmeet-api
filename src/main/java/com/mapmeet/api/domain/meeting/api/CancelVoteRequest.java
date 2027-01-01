package com.mapmeet.api.domain.meeting.api;

import jakarta.validation.constraints.NotNull;

/** 취소 요청에 대한 표. 빠뜨린 값을 반대로 세지 않도록 필수로 받는다 */
public record CancelVoteRequest(@NotNull Boolean agree) {

}
