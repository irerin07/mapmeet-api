package com.mapmeet.api.domain.meeting.repository;

import com.mapmeet.api.domain.meeting.domain.Participation;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ParticipationRepository extends JpaRepository<Participation, Long>, MyMeetingRepository {

}
