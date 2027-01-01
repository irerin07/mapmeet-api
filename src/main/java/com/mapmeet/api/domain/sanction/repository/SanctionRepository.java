package com.mapmeet.api.domain.sanction.repository;

import com.mapmeet.api.domain.sanction.domain.Sanction;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SanctionRepository extends JpaRepository<Sanction, Long> {

}
