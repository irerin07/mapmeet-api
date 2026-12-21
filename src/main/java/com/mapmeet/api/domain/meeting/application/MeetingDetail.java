package com.mapmeet.api.domain.meeting.application;

import com.mapmeet.api.domain.meeting.domain.Meeting;

/** 모임 상세. 방장·장소·카테고리를 읽어 둔 모임과, 지금 기준으로 신청 마감인지 */
public record MeetingDetail(Meeting meeting, boolean applicationClosed) {

}
