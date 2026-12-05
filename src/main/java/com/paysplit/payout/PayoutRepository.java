package com.paysplit.payout;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PayoutRepository extends JpaRepository<Payout, Long> {

    List<Payout> findByBeneficiaryId(Long beneficiaryId);
}