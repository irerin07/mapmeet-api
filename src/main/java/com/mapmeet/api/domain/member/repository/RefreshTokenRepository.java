package com.mapmeet.api.domain.member.repository;

import java.util.Optional;

import com.mapmeet.api.domain.member.domain.RefreshToken;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

}
