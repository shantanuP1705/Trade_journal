package com.tradeiq.connector.repository;

import com.tradeiq.connector.entity.ConnectorOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConnectorOrderRepository extends JpaRepository<ConnectorOrder, Long> {

    Optional<ConnectorOrder> findByConnectionIdAndTicket(Long connectionId, Long ticket);
}
