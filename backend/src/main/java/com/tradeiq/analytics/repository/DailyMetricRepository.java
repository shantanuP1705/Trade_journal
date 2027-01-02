package com.tradeiq.analytics.repository;

import com.tradeiq.analytics.entity.DailyMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyMetricRepository extends JpaRepository<DailyMetric, Long> {
    List<DailyMetric> findByUserIdAndMetricDateBetweenOrderByMetricDateAsc(Long userId, LocalDate from, LocalDate to);
    Optional<DailyMetric> findByUserIdAndAccountIdAndMetricDate(Long userId, Long accountId, LocalDate metricDate);
    Optional<DailyMetric> findByUserIdAndAccountIsNullAndMetricDate(Long userId, LocalDate metricDate);
}
