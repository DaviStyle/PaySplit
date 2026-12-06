package com.paysplit.virtualaccount;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VirtualAccountRepository extends JpaRepository<VirtualAccount, Long> {

    Optional<VirtualAccount> findByUserId(Long userId);

    Optional<VirtualAccount> findByCustomerCode(String customerCode);
}
