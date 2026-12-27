package com.tradeiq.connector.repository;

import com.tradeiq.connector.entity.ConnectorPosition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConnectorPositionRepository extends JpaRepository<ConnectorPosition, Long> {

    long deleteAllByConnectionId(Long connectionId);
}
