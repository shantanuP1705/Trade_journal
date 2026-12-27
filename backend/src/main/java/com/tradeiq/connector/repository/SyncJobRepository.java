package com.tradeiq.connector.repository;

import com.tradeiq.connector.entity.SyncJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SyncJobRepository extends JpaRepository<SyncJob, Long> {

    Optional<SyncJob> findByConnectionId(Long connectionId);
}
