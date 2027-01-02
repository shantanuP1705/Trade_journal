package com.tradeiq.analytics.repository;

import com.tradeiq.analytics.entity.Strategy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StrategyRepository extends JpaRepository<Strategy, Long> {
    List<Strategy> findByUserIdOrderByNameAsc(Long userId);
    Optional<Strategy> findByIdAndUserId(Long id, Long userId);
    Optional<Strategy> findByUserIdAndNameIgnoreCase(Long userId, String name);
}
