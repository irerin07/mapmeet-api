package com.mapmeet.api.domain.member.repository;

import com.mapmeet.api.domain.member.domain.WithdrawnMemberArchive;

import org.springframework.data.jpa.repository.JpaRepository;

public interface WithdrawnMemberArchiveRepository extends JpaRepository<WithdrawnMemberArchive, Long> {

}
