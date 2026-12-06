package com.paysplit.kyc;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface KycRepository extends JpaRepository<KycRecord, Long> {

    Optional<KycRecord> findByUserId(Long userId);

    @org.springframework.data.jpa.repository.Query("select k.userId from KycRecord k where k.status = com.paysplit.kyc.KycStatus.APPROVED")
    java.util.List<Long> findApprovedUserIds();

    boolean existsByIdHashAndUserIdNot(String idHash, Long userId);
}
