package com.tradex.learning.repository;

import com.tradex.learning.entity.LearningModule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface LearningModuleRepository extends JpaRepository<LearningModule, UUID> {
    List<LearningModule> findAllByOrderBySortOrderAsc();
}
