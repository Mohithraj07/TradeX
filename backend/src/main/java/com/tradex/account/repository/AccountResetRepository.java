package com.tradex.account.repository;

import com.tradex.account.entity.AccountReset;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AccountResetRepository extends JpaRepository<AccountReset, UUID> {
    List<AccountReset> findByUserIdOrderByResetAtDesc(UUID userId);
}
