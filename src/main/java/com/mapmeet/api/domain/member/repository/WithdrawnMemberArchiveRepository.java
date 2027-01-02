package com.mapmeet.api.domain.member.repository;

import java.util.Collection;
import java.util.Set;

import com.mapmeet.api.domain.member.domain.WithdrawnMemberArchive;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WithdrawnMemberArchiveRepository extends JpaRepository<WithdrawnMemberArchive, Long> {

	/** 이 회원들 중 개인정보를 아직 보관하고 있는 회원 */
	@Query("select a.memberId from WithdrawnMemberArchive a where a.memberId in :memberIds")
	Set<Long> findArchivedIdsIn(@Param("memberIds") Collection<Long> memberIds);

}
