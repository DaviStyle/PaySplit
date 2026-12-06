package com.paysplit.splitrule;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SplitRuleRepository extends JpaRepository<SplitRule, Long> {

    List<SplitRule> findByUserIdOrderByPriorityAscCreatedAtAsc(Long userId);

    List<SplitRule> findByUserIdAndStatus(Long userId, SplitRuleStatus status);

    Optional<SplitRule> findByIdAndUserId(Long id, Long userId);

    Optional<SplitRule> findByWalletId(Long walletId);

    Optional<SplitRule> findByBeneficiaryId(Long beneficiaryId);

    long countByUserIdAndStatus(Long userId, SplitRuleStatus status);
}
