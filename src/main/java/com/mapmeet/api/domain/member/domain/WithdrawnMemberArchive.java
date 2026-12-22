package com.mapmeet.api.domain.member.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mapmeet.api.global.common.Gender;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 탈퇴 회원 개인정보 분리 보관 (분쟁 대응, 탈퇴 후 1년). 운영자만 조회한다. 행은 withdraw_member 프로시저가 만들고
 * purge_withdrawn_member가 지운다. 애플리케이션은 읽기만 한다.
 */
@Entity
@Table(name = "withdrawn_member_archive")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WithdrawnMemberArchive {

	@Id
	@Column(name = "member_id")
	private Long memberId;

	@MapsId
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id")
	private Member member;

	@Column(length = 255)
	private String email;

	@Column(name = "real_name", nullable = false, length = 50)
	private String realName;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, columnDefinition = "enum('MALE','FEMALE')")
	private Gender gender;

	@Column(name = "birth_date", nullable = false)
	private LocalDate birthDate;

	@Column(nullable = false, length = 20)
	private String nickname;

	/** 이미지 파일도 1년 보관. 파기 배치가 저장소 파일까지 지운다 */
	@Column(name = "profile_image_url", length = 500)
	private String profileImageUrl;

	@Column(name = "withdrawn_at", nullable = false)
	private LocalDateTime withdrawnAt;

	/** withdrawn_at + 1년 */
	@Column(name = "purge_at", nullable = false)
	private LocalDateTime purgeAt;

}
