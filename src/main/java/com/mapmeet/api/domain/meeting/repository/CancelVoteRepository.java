package com.mapmeet.api.domain.meeting.repository;

import com.mapmeet.api.domain.meeting.domain.CancelVote;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CancelVoteRepository extends JpaRepository<CancelVote, Long> {

}
