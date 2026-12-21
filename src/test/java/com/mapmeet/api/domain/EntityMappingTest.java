package com.mapmeet.api.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.chat.domain.ChatMessage;
import com.mapmeet.api.domain.meeting.domain.AgeBand;
import com.mapmeet.api.domain.meeting.domain.CancelRequest;
import com.mapmeet.api.domain.meeting.domain.CancelVote;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.MeetingStatus;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.meeting.domain.ParticipationRole;
import com.mapmeet.api.domain.meeting.domain.ParticipationStatus;
import com.mapmeet.api.domain.member.domain.Gender;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.member.domain.MemberStatus;
import com.mapmeet.api.domain.member.domain.RefreshToken;
import com.mapmeet.api.domain.member.domain.WithdrawnMemberArchive;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.domain.PlaceSource;
import com.mapmeet.api.domain.report.domain.Report;
import com.mapmeet.api.domain.report.domain.ReportReasonCode;
import com.mapmeet.api.domain.report.domain.ReportStatus;
import com.mapmeet.api.domain.report.domain.ReportType;
import com.mapmeet.api.domain.sanction.domain.PenaltyEvent;
import com.mapmeet.api.domain.sanction.domain.PenaltyType;
import com.mapmeet.api.domain.sanction.domain.Sanction;
import com.mapmeet.api.domain.sanction.domain.SanctionType;
import com.mapmeet.api.support.RepositoryTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

/**
 * 엔티티를 실제 MySQL(Flyway V1 스키마)에 저장했다가 다시 읽어 매핑을 확인한다. 저장 후 flush·clear로 영속성 컨텍스트를 비워 DB
 * 값으로 다시 읽는다.
 */
class EntityMappingTest extends RepositoryTestSupport {

	private static final GeometryFactory WGS84 = new GeometryFactory(new PrecisionModel(), 4326);

	private static final LocalDateTime MEET_AT = LocalDateTime.of(2027, 1, 10, 19, 0);

	private Member host;

	private Member guest;

	private Place place;

	private Category food;

	@BeforeEach
	void setUp() {
		host = em.merge(member("host@test.dev", "방장", Gender.MALE, "1"));
		guest = em.merge(member("guest@test.dev", "참가자", Gender.FEMALE, "2"));
		// JTS 좌표는 (경도, 위도) 순서
		place = em.merge(Place.builder()
			.source(PlaceSource.SANGGA)
			.sourceId("S-1")
			.name("스타벅스 시청점")
			.districtCode("11140")
			.location(WGS84.createPoint(new Coordinate(126.9780, 37.5665)))
			.dataVersion("202609")
			.build());
		food = em.createQuery("select c from Category c where c.code = 'FOOD'", Category.class).getSingleResult();
	}

	@Test
	void 회원_기본값과_한글이_저장된다() {
		Long id = host.getId();
		reload();
		Member found = em.find(Member.class, id);
		assertThat(found.getNickname()).isEqualTo("방장");
		assertThat(found.getStatus()).isEqualTo(MemberStatus.ACTIVE);
		assertThat(found.getBirthDate()).isEqualTo(LocalDate.of(1995, 1, 1));
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getUpdatedAt()).isNotNull();
	}

	@Test
	void 좌표는_위도_경도가_뒤바뀌지_않는다() {
		Long id = place.getId();
		reload();
		Point location = em.find(Place.class, id).getLocation();
		assertThat(location.getX()).isEqualTo(126.9780); // 경도
		assertThat(location.getY()).isEqualTo(37.5665); // 위도
		// MySQL이 보는 위도·경도도 같아야 한다 (SRID 4326은 MySQL에서 위도가 먼저)
		Object[] latLng = (Object[]) em
			.createNativeQuery("select ST_Latitude(location), ST_Longitude(location) from place where id = :id")
			.setParameter("id", id)
			.getSingleResult();
		assertThat(((Number) latLng[0]).doubleValue()).isEqualTo(37.5665);
		assertThat(((Number) latLng[1]).doubleValue()).isEqualTo(126.9780);
	}

	@Test
	void SQL로_적재한_좌표도_같은_축으로_읽힌다() {
		em.createNativeQuery("""
				insert into place (source, source_id, name, location, data_version)
				values ('PARK', 'P-1', '서울숲공원', ST_GeomFromText('POINT(37.5444 127.0374)', 4326), '202609')""")
			.executeUpdate();
		reload();
		Place park = em.createQuery("select p from Place p where p.sourceId = 'P-1'", Place.class).getSingleResult();
		assertThat(park.getLocation().getX()).isEqualTo(127.0374);
		assertThat(park.getLocation().getY()).isEqualTo(37.5444);
	}

	@Test
	void 모임_연령대_SET과_방장_참가_행이_저장된다() {
		Meeting meeting = em.merge(meeting(EnumSet.of(AgeBand.THIRTIES, AgeBand.TWENTIES)));
		em.persist(Participation.host(meeting));
		Long id = meeting.getId();
		reload();

		Meeting found = em.find(Meeting.class, id);
		assertThat(found.getAgeBands()).containsExactly(AgeBand.TWENTIES, AgeBand.THIRTIES);
		assertThat(found.getStatus()).isEqualTo(MeetingStatus.RECRUITING);
		assertThat(found.getApprovedCount()).isEqualTo(1);
		assertThat(found.getHost().getNickname()).isEqualTo("방장");
		String raw = (String) em.createNativeQuery("select age_bands from meeting where id = :id")
			.setParameter("id", id)
			.getSingleResult();
		assertThat(raw).isEqualTo("20S,30S");

		Participation hostRow = em
			.createQuery("select p from Participation p where p.meeting.id = :id", Participation.class)
			.setParameter("id", id)
			.getSingleResult();
		assertThat(hostRow.getRole()).isEqualTo(ParticipationRole.HOST);
		assertThat(hostRow.getStatus()).isEqualTo(ParticipationStatus.APPROVED);
		assertThat(hostRow.getRequestedAt()).isNotNull();
	}

	@Test
	void 연령대가_비어_있으면_NULL로_저장된다() {
		Long id = em.merge(meeting(EnumSet.noneOf(AgeBand.class))).getId();
		reload();
		assertThat(em.find(Meeting.class, id).getAgeBands()).isEmpty();
		Object raw = em.createNativeQuery("select age_bands from meeting where id = :id")
			.setParameter("id", id)
			.getSingleResult();
		assertThat(raw).isNull();
	}

	@Test
	void 거절된_모임_재신청은_DB_트리거가_막는다() {
		Meeting meeting = em.merge(meeting(null));
		em.persist(Participation.request(meeting, guest));
		em.flush();
		em.createNativeQuery("update participation set status = 'REJECTED' where member_id = :m")
			.setParameter("m", guest.getId())
			.executeUpdate();

		// IDENTITY 전략이라 persist 시점에 INSERT가 바로 나간다
		assertThatThrownBy(() -> em.persist(Participation.request(meeting, guest)))
			.hasStackTraceContaining("REAPPLY_REJECTED");
	}

	@Test
	void 취소_요청_투표_채팅_제재_신고가_저장된다() {
		Meeting meeting = em.merge(meeting(null));
		Participation hostRow = em.merge(Participation.host(meeting));
		Participation guestRow = em.merge(Participation.request(meeting, guest));

		CancelRequest request = em.merge(new CancelRequest(meeting, "개인 사정", 1, MEET_AT.minusHours(5)));
		em.persist(new CancelVote(request, guest, true));
		ChatMessage message = em.merge(new ChatMessage(meeting, guest, "안녕하세요"));
		em.persist(new RefreshToken(host, "a".repeat(64), "f".repeat(36), MEET_AT.plusDays(14)));

		PenaltyEvent noShow = em.merge(new PenaltyEvent(guest, PenaltyType.NO_SHOW, guestRow, MEET_AT.plusMinutes(40)));
		em.persist(Sanction.builder()
			.member(guest)
			.type(SanctionType.WARNING)
			.penaltyEvent(noShow)
			.startsAt(MEET_AT.plusMinutes(40))
			.build());
		em.persist(Sanction.builder()
			.member(host)
			.type(SanctionType.CREATE_RESTRICT_7D)
			.startsAt(MEET_AT)
			.endsAt(MEET_AT.plusDays(7))
			.build());

		em.persist(Report.attendanceAppeal(guest, guestRow, "도착했는데 QR이 안 찍혔어요"));
		em.persist(Report.cancelAppeal(guest, meeting, "사유가 납득되지 않아요"));
		em.persist(Report.againstMessage(host, message, ReportReasonCode.SPAM, "광고"));
		em.persist(Report.againstMember(host, guest, ReportReasonCode.HARASSMENT, "비매너"));
		reload();

		assertThat(count("CancelVote")).isEqualTo(1);
		assertThat(count("RefreshToken")).isEqualTo(1);
		assertThat(count("PenaltyEvent")).isEqualTo(1);
		assertThat(count("Sanction")).isEqualTo(2);
		assertThat(em.createQuery("select r from Report r order by r.id", Report.class).getResultList())
			.extracting(Report::getType, Report::getStatus)
			.containsExactly(org.assertj.core.groups.Tuple.tuple(ReportType.ATTENDANCE_APPEAL, ReportStatus.RECEIVED),
					org.assertj.core.groups.Tuple.tuple(ReportType.CANCEL_APPEAL, ReportStatus.RECEIVED),
					org.assertj.core.groups.Tuple.tuple(ReportType.GENERAL, ReportStatus.RECEIVED),
					org.assertj.core.groups.Tuple.tuple(ReportType.GENERAL, ReportStatus.RECEIVED));
		assertThat(em.find(Participation.class, hostRow.getId()).getRole()).isEqualTo(ParticipationRole.HOST);
	}

	@Test
	void 리프레시_토큰의_로그인_묶음과_사용_시각이_저장된다() {
		String familyId = "0b6f3c1e-8d2a-4f5b-9c7e-1a2b3c4d5e6f";
		RefreshToken unused = em.merge(new RefreshToken(host, "b".repeat(64), familyId, MEET_AT.plusDays(14)));
		RefreshToken used = em.merge(new RefreshToken(host, "c".repeat(64), familyId, MEET_AT.plusDays(14)));
		em.flush();
		// 사용 표시는 운영 코드에서 조건부 UPDATE(RefreshTokenRepository.markUsedIfUnused)로만 한다
		em.createNativeQuery("update refresh_token set used_at = :now where id = :id")
			.setParameter("now", MEET_AT)
			.setParameter("id", used.getId())
			.executeUpdate();
		reload();

		RefreshToken foundUnused = em.find(RefreshToken.class, unused.getId());
		assertThat(foundUnused.getFamilyId()).isEqualTo(familyId);
		assertThat(foundUnused.getUsedAt()).isNull();
		assertThat(em.find(RefreshToken.class, used.getId()).getUsedAt()).isEqualTo(MEET_AT);
	}

	@Test
	void 탈퇴_프로시저가_만든_보관_정보를_엔티티로_읽는다() {
		em.flush();
		em.createNativeQuery("call withdraw_member(:id, '2027-01-20 00:00:00')")
			.setParameter("id", guest.getId())
			.executeUpdate();
		Long id = guest.getId();
		reload();

		Member withdrawn = em.find(Member.class, id);
		assertThat(withdrawn.getStatus()).isEqualTo(MemberStatus.WITHDRAWN);
		assertThat(withdrawn.getNickname()).isNull();
		WithdrawnMemberArchive archive = em.find(WithdrawnMemberArchive.class, id);
		assertThat(archive.getNickname()).isEqualTo("참가자");
		assertThat(archive.getGender()).isEqualTo(Gender.FEMALE);
		assertThat(archive.getPurgeAt()).isEqualTo(LocalDateTime.of(2028, 1, 20, 0, 0));
	}

	private Member member(String email, String nickname, Gender gender, String ciSeed) {
		return Member.builder()
			.email(email)
			.passwordHash("{bcrypt}x")
			.realName("홍길동")
			.gender(gender)
			.birthDate(LocalDate.of(1995, 1, 1))
			.ciHash(ciSeed.repeat(64))
			.nickname(nickname)
			.build();
	}

	private Meeting meeting(EnumSet<AgeBand> ageBands) {
		return Meeting.builder()
			.host(host)
			.place(place)
			.category(food)
			.title("저녁 모임")
			.description("같이 저녁 먹어요")
			.meetAt(MEET_AT)
			.capacity(4)
			.joinType(JoinType.APPROVAL)
			.ageBands(ageBands)
			.cancelDeadlineAt(MEET_AT.minusHours(2))
			.checkinStartAt(MEET_AT.minusMinutes(20))
			.checkinEndAt(MEET_AT.plusMinutes(40))
			.build();
	}

	private long count(String entity) {
		return em.createQuery("select count(e) from " + entity + " e", Long.class).getSingleResult();
	}

	private void reload() {
		em.flush();
		em.clear();
	}

}
