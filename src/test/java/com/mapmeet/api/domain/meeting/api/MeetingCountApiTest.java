package com.mapmeet.api.domain.meeting.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;

/** 비회원이 보는 시군구·카테고리별 모임 수 API. 세는 조건은 DistrictMeetingCountQueryTest가 맡는다 */
class MeetingCountApiTest extends IntegrationTestSupport {

	/** 2026년 개편으로 새로 생겨 대표 위치가 없는 구. 회원용 묶음은 여기서 장소의 평균 위치를 준다 */
	private static final String SEOHAE_GU = "28275";

	@Autowired
	JdbcTemplate jdbcTemplate;

	@Test
	void 로그인하지_않아도_신청_가능한_모임_수를_받고_장소와_위치는_받지_않는다() throws Exception {
		Place place = fixtures.place(37.5500, 126.6700, SEOHAE_GU);
		fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		Meeting full = fixtures.meeting(fixtures.member(), (m) -> m.place(place));
		this.jdbcTemplate.update("update meeting set status = 'FULL' where id = ?", full.getId());

		// STRICT: 응답에 적지 않은 필드(위도·경도·장소 이름 등)가 있으면 실패한다
		this.mockMvc.perform(get("/api/meeting-counts")).andExpect(status().isOk()).andExpect(content().json("""
				{"data": [{"districtCode": "28275", "provinceName": "인천광역시", "name": "서해구", "meetingCount": 1,
				           "categories": [{"code": "FOOD", "name": "맛집", "meetingCount": 1}]}]}
				""", JsonCompareMode.STRICT));
	}

}
