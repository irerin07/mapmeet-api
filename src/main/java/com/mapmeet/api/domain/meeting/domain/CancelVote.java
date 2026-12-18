package com.mapmeet.api.domain.meeting.domain;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.member.domain.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import org.hibernate.annotations.CreationTimestamp;

/** 방장 취소 요청에 대한 참가자 투표. 1인 1표 */
@Entity
@Table(name = "cancel_vote")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CancelVote {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "cancel_request_id", nullable = false)
	private CancelRequest cancelRequest;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "member_id", nullable = false)
	private Member member;

	@Column(nullable = false)
	private boolean agree;

	@CreationTimestamp
	@Column(name = "voted_at", nullable = false, updatable = false)
	private LocalDateTime votedAt;

	public CancelVote(CancelRequest cancelRequest, Member member, boolean agree) {
		this.cancelRequest = cancelRequest;
		this.member = member;
		this.agree = agree;
	}

}
