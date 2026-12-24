package com.mapmeet.api.domain.meeting.domain;

import lombok.Builder;

/** 내 모임·지난 모임을 거르는 조건. 고르지 않은 조건은 거르지 않는다 */
@Builder
public record MyMeetingFilter() {

}
