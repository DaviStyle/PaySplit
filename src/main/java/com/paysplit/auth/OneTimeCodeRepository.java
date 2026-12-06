package com.paysplit.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OneTimeCodeRepository extends JpaRepository<OneTimeCode, Long> {

    Optional<OneTimeCode> findFirstByUserIdAndPurposeAndUsedAtIsNullOrderByCreatedAtDesc(Long userId, CodePurpose purpose);

    List<OneTimeCode> findByUserIdAndPurposeAndUsedAtIsNull(Long userId, CodePurpose purpose);
}
