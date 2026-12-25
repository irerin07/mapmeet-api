package com.mapmeet.api.domain.meeting.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mapmeet.api.domain.meeting.domain.ApplicantRow;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.global.paging.PagedResult;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/** 방장이 보는 신청자 목록 쿼리 */
class ApplicantQueryTest extends RepositoryTestSupport {

	@Autowired
	ParticipationRepository participationRepository;

	@Test
	void 그_모임의_승인_대기_신청만_먼저_신청한_순으로_준다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation first = fixtures.requested(meeting, fixtures.member());
		fixtures.approved(meeting, fixtures.member());
		setStatus(fixtures.requested(meeting, fixtures.member()), "REJECTED");
		setStatus(fixtures.requested(meeting, fixtures.member()), "CANCELED");
		Participation last = fixtures.requested(meeting, fixtures.member());
		fixtures.requested(fixtures.meeting(fixtures.member()), fixtures.member());

		PagedResult<ApplicantRow> applicants = this.participationRepository.findApplicants(meeting.getId(), 1, 20);

		assertThat(applicants.items()).extracting(ApplicantRow::participationId)
			.containsExactly(first.getId(), last.getId());
	}

	@Test
	void 페이지로_나누고_다음_페이지가_있는지_알려_준다() {
		Meeting meeting = fixtures.meeting(fixtures.member());
		Participation first = fixtures.requested(meeting, fixtures.member());
		Participation second = fixtures.requested(meeting, fixtures.member());

		PagedResult<ApplicantRow> page1 = this.participationRepository.findApplicants(meeting.getId(), 1, 1);
		PagedResult<ApplicantRow> page2 = this.participationRepository.findApplicants(meeting.getId(), 2, 1);

		assertThat(page1.items()).extracting(ApplicantRow::participationId).containsExactly(first.getId());
		assertThat(page1.page().hasNext()).isTrue();
		assertThat(page2.items()).extracting(ApplicantRow::participationId).containsExactly(second.getId());
		assertThat(page2.page().hasNext()).isFalse();
	}

	private void setStatus(Participation participation, String status) {
		em.flush();
		em.createNativeQuery("update participation set status = :status where id = :id")
			.setParameter("status", status)
			.setParameter("id", participation.getId())
			.executeUpdate();
	}

}
