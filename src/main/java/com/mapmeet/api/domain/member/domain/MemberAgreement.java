package com.mapmeet.api.domain.member.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회원이 동의한 약관 한 건. 어떤 버전에 언제 동의했는지 남긴다 */
@Entity
@Table(name = "member_agreement")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberAgreement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false,
			columnDefinition = "enum('TERMS_OF_SERVICE','PRIVACY_COLLECTION','CI_RETENTION','LOCATION_SERVICE','MARKETING')")
	private AgreementType type;

	@Column(nullable = false, length = 20)
	private String version;

	@Column(name = "agreed_at", nullable = false)
	private LocalDateTime agreedAt;

	private MemberAgreement(Member member, AgreementType type, LocalDateTime agreedAt) {
		this.member = member;
		this.type = type;
		this.version = type.version();
		this.agreedAt = agreedAt;
	}

	/** 지금 버전의 약관에 동의한 기록 */
	public static MemberAgreement agree(Member member, AgreementType type, LocalDateTime agreedAt) {
		return new MemberAgreement(member, type, agreedAt);
	}

}
