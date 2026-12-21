package com.mapmeet.api.domain.member.repository;

import java.util.Optional;

import com.mapmeet.api.domain.member.domain.Member;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long>, MemberLockRepository {

	Optional<Member> findByEmail(String email);

	Optional<Member> findByCiHash(String ciHash);

}
