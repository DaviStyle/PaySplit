package com.paysplit.wallet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    List<Wallet> findByUserIdAndActiveTrueOrderByCreatedAtAsc(Long userId);

    /** Ownership is part of the query: another user's wallet is simply "not found". */
    Optional<Wallet> findByIdAndUserIdAndActiveTrue(Long id, Long userId);
}
