package com.mapmeet.api.domain.member.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.global.common.BaseTimeEntity;
import com.mapmeet.api.global.common.Gender;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원. 탈퇴하면 행은 남기고 개인정보 컬럼을 비운다({@link #withdraw}). 탈퇴 회원이 아니면 비밀번호·실명·성별·생년월일·닉네임이 반드시
 * 있어야 한다(ck_member_profile).
 */
@Entity
@Table(name = "member")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** 로그인 ID. 탈퇴 시 비운다 */
	@Column(length = 255)
	private String email;

	@Column(name = "password_hash", length = 100)
	private String passwordHash;

	/** 본인인증 실명 */
	@Column(name = "real_name", length = 50)
	private String realName;

	@Enumerated(EnumType.STRING)
	@Column(columnDefinition = "enum('MALE','FEMALE')")
	private Gender gender;

	/** 만 나이 계산용 */
	@Column(name = "birth_date")
	private LocalDate birthDate;

	/** HMAC-SHA256(CI). 원문 CI는 저장하지 않는다 */
	@Column(name = "ci_hash", length = 64, columnDefinition = "char(64)")
	private String ciHash;

	@Column(length = 20)
	private String nickname;

	@Column(name = "profile_image_url", length = 500)
	private String profileImageUrl;

	@Column(length = 300)
	private String bio;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('USER','ADMIN')")
	private MemberRole role;

	@Enumerated(EnumType.STRING)
	@Column(name = "verification_level", nullable = false, columnDefinition = "enum('PHONE','ID_CARD')")
	private VerificationLevel verificationLevel;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('ACTIVE','BANNED','WITHDRAWN')")
	private MemberStatus status;

	/** 참가·개설 제한 종료 시각 (sanction의 캐시) */
	@Column(name = "restricted_until")
	private LocalDateTime restrictedUntil;

	/**
	 * 모임 개설만 막는 제한 종료 시각 (과도한 생성·취소). {@code MemberRestrictionRepository}가 이 칸만 바꾼다.
	 * sanction 행 없이 이 칸만으로도 {@link RejoinRestriction}이 제한이 끝날 때까지 재가입을 막는다
	 */
	@Column(name = "create_restricted_until")
	private LocalDateTime createRestrictedUntil;

	@Column(name = "withdrawn_at")
	private LocalDateTime withdrawnAt;

	@Builder
	private Member(String email, String passwordHash, String realName, Gender gender, LocalDate birthDate,
			String ciHash, String nickname) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.realName = realName;
		this.gender = gender;
		this.birthDate = birthDate;
		this.ciHash = ciHash;
		this.nickname = nickname;
		this.role = MemberRole.USER;
		this.verificationLevel = VerificationLevel.PHONE;
		this.status = MemberStatus.ACTIVE;
	}

	/** 7일·30일 참가 제한의 종료 시각을 쓴다 (sanction의 캐시). 제한 기간에는 참가와 개설을 모두 막는다 */
	public void restrictUntil(LocalDateTime until) {
		this.restrictedUntil = until;
	}

	/**
	 * 탈퇴한다. 행은 남기고 개인정보를 비운다. 1년 보관할 값은 비우기 전에 {@link WithdrawnMemberArchive}로 옮긴다. 탈퇴해도
	 * 되는지는 부르는 쪽이 회원을 잠그고 먼저 확인한다
	 */
	public void withdraw(LocalDateTime now) {
		this.email = null;
		this.passwordHash = null;
		this.realName = null;
		this.gender = null;
		this.birthDate = null;
		this.ciHash = null;
		this.nickname = null;
		this.profileImageUrl = null;
		this.bio = null;
		this.status = MemberStatus.WITHDRAWN;
		this.withdrawnAt = now;
	}

	/** 영구 정지된 회원인지 */
	public boolean isBanned() {
		return this.status == MemberStatus.BANNED;
	}

	/** 탈퇴한 회원인지 */
	public boolean isWithdrawn() {
		return this.status == MemberStatus.WITHDRAWN;
	}

	/** 참가 제한 중인지. 종료 시각이 되면 풀린다 */
	public boolean isRestrictedAt(LocalDateTime now) {
		return this.restrictedUntil != null && this.restrictedUntil.isAfter(now);
	}

	/** 모임 개설 제한 중인지. 종료 시각이 되면 풀린다 */
	public boolean isCreateRestrictedAt(LocalDateTime now) {
		return this.createRestrictedUntil != null && this.createRestrictedUntil.isAfter(now);
	}

}
