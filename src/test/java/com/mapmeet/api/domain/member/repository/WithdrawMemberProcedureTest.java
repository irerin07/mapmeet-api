package com.mapmeet.api.domain.member.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.mapmeet.api.domain.member.domain.Gender;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.RejoinRestriction;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.Test;

/**
 * 탈퇴 프로시저(withdraw_member)가 CI를 재가입 제한으로 옮기는 규칙. 모임 개설 제한은 제재 이력이 아니지만, 탈퇴할 때 진행 중이면 그
 * 제한이 끝날 때까지 같은 CI로 재가입할 수 없다.
 */
class WithdrawMemberProcedureTest extends RepositoryTestSupport {

	private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 4, 10, 0);

	private static final String CI = "7".repeat(64);

	@Test
	void 개설_제한이_진행_중인_회원이_탈퇴하면_CI를_개설_제한_종료_시각까지_남긴다() {
		Member member = member();
		restrictCreate(member, NOW.plusDays(3));

		withdraw(member);

		assertThat(rejoinRestrictions()).containsExactly("CREATE_RESTRICTED/2027-01-07T10:00");
	}

	@Test
	void 개설_제한이_탈퇴_시각에_정확히_끝났으면_CI를_남기지_않는다() {
		Member member = member();
		restrictCreate(member, NOW);

		withdraw(member);

		assertThat(rejoinRestrictions()).isEmpty();
	}

	@Test
	void 참가_제한_이력도_있으면_제재_이력으로_1년_남긴다() {
		Member member = member();
		restrictCreate(member, NOW.plusDays(3));
		em.createNativeQuery(
				"insert into sanction (member_id, type, starts_at, ends_at) values (:id, 'RESTRICT_7D', :starts, :ends)")
			.setParameter("id", member.getId())
			.setParameter("starts", NOW.minusDays(30))
			.setParameter("ends", NOW.minusDays(23))
			.executeUpdate();

		withdraw(member);

		assertThat(rejoinRestrictions()).containsExactly("SANCTIONED/2028-01-04T10:00");
	}

	@Test
	void 개설_제한_사유의_재가입_제한을_엔티티로_읽는다() {
		Member member = member();
		restrictCreate(member, NOW.plusDays(3));
		withdraw(member);
		flushAndClear();

		RejoinRestriction restriction = em
			.createQuery("select r from RejoinRestriction r where r.ciHash = :ci", RejoinRestriction.class)
			.setParameter("ci", CI)
			.getSingleResult();

		assertThat(restriction.getReason().name()).isEqualTo("CREATE_RESTRICTED");
		assertThat(restriction.getExpiresAt()).isEqualTo(NOW.plusDays(3));
	}

	private Member member() {
		Member member = em.merge(Member.builder()
			.email("withdraw@test.dev")
			.passwordHash("{noop}x")
			.realName("홍길동")
			.gender(Gender.MALE)
			.birthDate(LocalDate.of(1995, 1, 1))
			.ciHash(CI)
			.nickname("탈퇴예정")
			.build());
		em.flush();
		return member;
	}

	private void restrictCreate(Member member, LocalDateTime until) {
		em.createNativeQuery("update member set create_restricted_until = :until where id = :id")
			.setParameter("until", until)
			.setParameter("id", member.getId())
			.executeUpdate();
	}

	private void withdraw(Member member) {
		em.createNativeQuery("call withdraw_member(:id, :now)")
			.setParameter("id", member.getId())
			.setParameter("now", NOW)
			.executeUpdate();
	}

	private List<String> rejoinRestrictions() {
		List<?> rows = em
			.createNativeQuery(
					"select concat(reason, '/', date_format(expires_at, '%Y-%m-%dT%H:%i')) from rejoin_restriction"
							+ " where ci_hash = :ci")
			.setParameter("ci", CI)
			.getResultList();
		return rows.stream().map(String::valueOf).toList();
	}

}
