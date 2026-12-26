package com.mapmeet.api.domain.sanction.repository;

import com.mapmeet.api.domain.sanction.domain.PenaltyEvent;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PenaltyEventRepository extends JpaRepository<PenaltyEvent, Long> {

}
