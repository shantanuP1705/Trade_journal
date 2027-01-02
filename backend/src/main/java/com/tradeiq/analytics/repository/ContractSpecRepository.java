package com.tradeiq.analytics.repository;

import com.tradeiq.analytics.entity.ContractSpec;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ContractSpecRepository extends JpaRepository<ContractSpec, Long> {
    Optional<ContractSpec> findBySymbolIgnoreCase(String symbol);
}
