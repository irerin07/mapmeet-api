package com.mapmeet.api.domain.member.repository;

import com.mapmeet.api.domain.member.domain.RefreshToken;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

}
