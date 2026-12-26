package com.tradex.profile.repository;

import com.tradex.profile.entity.LearningPreferences;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface LearningPreferencesRepository extends JpaRepository<LearningPreferences, UUID> {
    Optional<LearningPreferences> findByUserId(UUID userId);
}
