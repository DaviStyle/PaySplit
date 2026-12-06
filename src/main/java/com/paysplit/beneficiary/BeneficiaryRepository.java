package com.paysplit.beneficiary;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long> {

    List<Beneficiary> findByUserIdAndActiveTrueOrderByCreatedAtAsc(Long userId);

    Optional<Beneficiary> findByIdAndUserIdAndActiveTrue(Long id, Long userId);
}
