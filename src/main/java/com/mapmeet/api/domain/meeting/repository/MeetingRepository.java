package com.mapmeet.api.domain.meeting.repository;

import java.time.LocalDateTime;

import com.mapmeet.api.domain.meeting.domain.Meeting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

	@Query("select count(m) from Meeting m where m.host.id = :hostId and m.checkinEndAt > :now")
	long countActiveHostedMeetings(@Param("hostId") Long hostId, @Param("now") LocalDateTime now);

}
