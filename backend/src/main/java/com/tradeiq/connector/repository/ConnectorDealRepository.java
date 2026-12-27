package com.tradeiq.connector.repository;

import com.tradeiq.connector.entity.ConnectorDeal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConnectorDealRepository extends JpaRepository<ConnectorDeal, Long> {

    boolean existsByConnectionIdAndTicket(Long connectionId, Long ticket);

    List<ConnectorDeal> findAllByConnectionIdAndPositionIdOrderByDealTimeAscTicketAsc(
            Long connectionId, Long positionId
    );

    Optional<ConnectorDeal> findFirstByConnectionIdOrderByDealTimeDesc(Long connectionId);
}
