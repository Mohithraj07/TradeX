package com.tradex.profile.repository;

import com.tradex.profile.entity.OnboardingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface OnboardingStatusRepository extends JpaRepository<OnboardingStatus, UUID> {
    Optional<OnboardingStatus> findByUserId(UUID userId);
}
