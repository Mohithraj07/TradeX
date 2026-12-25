package com.tradex.watchlist.repository;

import com.tradex.watchlist.entity.Watchlist;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WatchlistRepository extends JpaRepository<Watchlist, UUID> {
    List<Watchlist> findByUserIdOrderBySortOrderAscCreatedAtAsc(UUID userId);
    Optional<Watchlist> findByIdAndUserId(UUID id, UUID userId);
}
