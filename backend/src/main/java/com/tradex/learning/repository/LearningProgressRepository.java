package com.tradex.learning.repository;

import com.tradex.learning.entity.LearningProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LearningProgressRepository extends JpaRepository<LearningProgress, UUID> {
    List<LearningProgress> findByUserId(UUID userId);
    Optional<LearningProgress> findByUserIdAndModuleId(UUID userId, UUID moduleId);
}
