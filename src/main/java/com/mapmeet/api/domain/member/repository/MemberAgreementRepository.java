package com.mapmeet.api.domain.member.repository;

import com.mapmeet.api.domain.member.domain.MemberAgreement;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberAgreementRepository extends JpaRepository<MemberAgreement, Long> {

}
