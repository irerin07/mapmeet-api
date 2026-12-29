package com.mapmeet.api.support;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import com.mapmeet.api.domain.category.domain.Category;
import com.mapmeet.api.domain.meeting.domain.JoinType;
import com.mapmeet.api.domain.meeting.domain.Meeting;
import com.mapmeet.api.domain.meeting.domain.Participation;
import com.mapmeet.api.domain.member.domain.Member;
import com.mapmeet.api.domain.place.domain.Place;
import com.mapmeet.api.domain.place.domain.PlaceSource;
import com.mapmeet.api.global.common.Gender;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 테스트 데이터 생성기. 기본값만으로 스키마 제약을 통과하는 행을 만들고, 필요한 값만 Consumer로 바꾼다.
 * <ul>
 * <li>통합 테스트: 호출마다 별도 트랜잭션으로 커밋된다 (반환 엔티티는 준영속).</li>
 * <li>리포지토리 테스트: 테스트 트랜잭션에 합류하고 끝나면 롤백된다.</li>
 * </ul>
 * 이메일·닉네임·CI 해시는 순번으로 겹치지 않게 만든다.
 */
public class TestFixtures {

	/** 픽스처 회원의 비밀번호 원문. 저장 값은 {noop} 접두어라 DelegatingPasswordEncoder로 검증된다 */
	public static final String RAW_PASSWORD = "password1!";

	private static final GeometryFactory WGS84 = new GeometryFactory(new PrecisionModel(), 4326);

	private static final AtomicLong SEQ = new AtomicLong();

	@PersistenceContext
	private EntityManager em;

	private final TransactionTemplate tx;

	private final Clock clock;

	public TestFixtures(PlatformTransactionManager transactionManager, Clock clock) {
		this.tx = new TransactionTemplate(transactionManager);
		this.clock = clock;
	}

	// ---- 회원 ----

	public Member member() {
		return member((builder) -> {
		});
	}

	public Member member(Consumer<Member.MemberBuilder> custom) {
		long n = SEQ.incrementAndGet();
		Member.MemberBuilder builder = Member.builder()
			.email("member" + n + "@test.mapmeet")
			.passwordHash("{noop}" + RAW_PASSWORD)
			.realName("테스트" + n)
			.gender(Gender.MALE)
			.birthDate(LocalDate.of(1995, 1, 1))
			.ciHash(String.format("%064d", n))
			.nickname("회원" + n);
		custom.accept(builder);
		return persist(builder.build());
	}

	/** 운영자 회원. 역할 변경 API가 없어 저장 후 SQL로 바꾼다 */
	public Member admin() {
		Member member = member();
		return this.tx.execute((status) -> {
			this.em.createNativeQuery("update member set role = 'ADMIN' where id = :id")
				.setParameter("id", member.getId())
				.executeUpdate();
			return managedAndRefreshed(Member.class, member.getId());
		});
	}

	// ---- 장소 · 카테고리 ----

	/** 서울시청 근처 장소 */
	public Place place() {
		return place(37.5665, 126.9780);
	}

	/** 서울 중구(11140) 장소 */
	public Place place(double latitude, double longitude) {
		return place(latitude, longitude, "11140");
	}

	/** districtCode가 null이면 시군구를 모르는 장소 */
	public Place place(double latitude, double longitude, String districtCode) {
		return place(latitude, longitude, (builder) -> builder.districtCode(districtCode));
	}

	/** 이름을 정한 장소 (검색용) */
	public Place place(String name, double latitude, double longitude) {
		return place(latitude, longitude, (builder) -> builder.name(name));
	}

	private Place place(double latitude, double longitude, Consumer<Place.PlaceBuilder> custom) {
		long n = SEQ.incrementAndGet();
		Place.PlaceBuilder builder = Place.builder()
			.source(PlaceSource.SANGGA)
			.sourceId("TEST-" + n)
			.name("테스트 장소 " + n)
			.roadAddress("서울특별시 중구 세종대로 110")
			.districtCode("11140")
			.location(WGS84.createPoint(new Coordinate(longitude, latitude))) // JTS는 (경도,
																				// 위도)
			.dataVersion("TEST");
		custom.accept(builder);
		return persist(builder.build());
	}

	/** V1 시드 카테고리: FOOD, SPORTS, TALK, ETC */
	public Category category(String code) {
		return this.em.createQuery("select c from Category c where c.code = :code", Category.class)
			.setParameter("code", code)
			.getSingleResult();
	}

	// ---- 모임 · 참가 ----

	/**
	 * 모집 중인 승인제 모임과 방장 참가 행. 기본 시각: 시계 기준 이틀 뒤 19:00 집합, 2시간 전 취소 마감, 체크인 -20분 ~ +40분. 같은
	 * 방장의 진행 중 모임이 그 시각에 있으면 10분씩 미룬다 (uk_meeting_active_meet_at).
	 */
	public Meeting meeting(Member host) {
		return meeting(host, (builder) -> {
		});
	}

	public Meeting meeting(Member host, Consumer<Meeting.MeetingBuilder> custom) {
		LocalDateTime meetAt = freeMeetAt(host);
		Meeting.MeetingBuilder builder = Meeting.builder()
			.host(host)
			.place(place())
			.category(category("FOOD"))
			.title("테스트 모임")
			.description("테스트 모임 설명")
			.meetAt(meetAt)
			.capacity(4)
			.joinType(JoinType.APPROVAL)
			.cancelDeadlineAt(meetAt.minusHours(2))
			.checkinStartAt(meetAt.minusMinutes(20))
			.checkinEndAt(meetAt.plusMinutes(40));
		custom.accept(builder);
		return this.tx.execute((status) -> {
			Meeting meeting = builder.build();
			this.em.persist(meeting);
			this.em.persist(Participation.host(meeting));
			return meeting;
		});
	}

	private LocalDateTime freeMeetAt(Member host) {
		LocalDateTime meetAt = LocalDate.now(this.clock).plusDays(2).atTime(19, 0);
		while (hasActiveMeetingAt(host, meetAt)) {
			meetAt = meetAt.plusMinutes(10);
		}

		return meetAt;
	}

	private boolean hasActiveMeetingAt(Member host, LocalDateTime meetAt) {
		return this.em.createQuery("""
				select count(m) > 0 from Meeting m
				where m.host.id = :hostId and m.meetAt = :meetAt
				  and m.status in (MeetingStatus.RECRUITING, MeetingStatus.FULL)
				""", Boolean.class)
			.setParameter("hostId", host.getId())
			.setParameter("meetAt", meetAt)
			.getSingleResult();
	}

	/** 참가 신청만 한 상태 (승인제 모임이면 REQUESTED) */
	public Participation requested(Meeting meeting, Member member) {
		return this.tx.execute((status) -> {
			Participation participation = Participation.request(this.em.getReference(Meeting.class, meeting.getId()),
					member);
			this.em.persist(participation);
			return participation;
		});
	}

	/** 승인된 참가자. 모임의 승인 인원을 올리고, 정원이 차면 FULL로 바꾼다 */
	public Participation approved(Meeting meeting, Member member) {
		return this.tx.execute((status) -> {
			Participation participation = Participation.request(this.em.getReference(Meeting.class, meeting.getId()),
					member);
			this.em.persist(participation);
			this.em.flush();
			this.em.createNativeQuery("update participation set status = 'APPROVED', decided_at = :now where id = :id")
				.setParameter("now", LocalDateTime.now(this.clock))
				.setParameter("id", participation.getId())
				.executeUpdate();
			this.em
				.createNativeQuery("update meeting set approved_count = approved_count + 1,"
						+ " status = IF(approved_count >= capacity, 'FULL', status) where id = :id")
				.setParameter("id", meeting.getId())
				.executeUpdate();
			this.em.refresh(this.em.find(Meeting.class, meeting.getId()));
			this.em.refresh(participation);
			return participation;
		});
	}

	// ---- 조회 ----

	/** DB의 현재 값으로 다시 읽는다 (SQL로 바뀐 값 확인용) */
	public <T> T find(Class<T> type, Object id) {
		return this.tx.execute((status) -> managedAndRefreshed(type, id));
	}

	private <T> T managedAndRefreshed(Class<T> type, Object id) {
		T entity = this.em.find(type, id);
		this.em.refresh(entity);
		return entity;
	}

	private <T> T persist(T entity) {
		return this.tx.execute((status) -> {
			this.em.persist(entity);
			return entity;
		});
	}

}
