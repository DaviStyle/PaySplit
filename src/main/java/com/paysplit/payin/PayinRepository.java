package com.paysplit.payin;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PayinRepository extends JpaRepository<Payin, Long> {

    Optional<Payin> findByProviderAndProviderReference(String provider, String providerReference);

    Optional<Payin> findByProviderReference(String providerReference);

    List<Payin> findByUserIdAndCycleKey(Long userId, String cycleKey);

    @Query("select coalesce(sum(p.amount), 0) from Payin p where p.userId = :userId and p.cycleKey = :cycleKey")
    long totalForCycle(Long userId, String cycleKey);

    @Query("select distinct p.userId from Payin p where p.cycleKey = :cycleKey")
    List<Long> usersWithPayinInCycle(String cycleKey);
}
