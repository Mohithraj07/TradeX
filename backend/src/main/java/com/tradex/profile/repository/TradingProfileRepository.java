package com.tradex.profile.repository;

import com.tradex.profile.entity.TradingProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface TradingProfileRepository extends JpaRepository<TradingProfile, UUID> {
    Optional<TradingProfile> findByUserId(UUID userId);
}
