package com.tradeiq.connector.service;

import com.tradeiq.account.entity.AccountPlatform;
import com.tradeiq.account.entity.AccountStatus;
import com.tradeiq.account.entity.TradingAccount;
import com.tradeiq.account.service.AccountService;
import com.tradeiq.common.exception.BadRequestException;
import com.tradeiq.common.exception.ResourceNotFoundException;
import com.tradeiq.common.exception.UnauthorizedException;
import com.tradeiq.connector.dto.AccountSnapshotRequest;
import com.tradeiq.connector.dto.ConnectorRegisterResponse;
import com.tradeiq.connector.dto.DealRequest;
import com.tradeiq.connector.dto.DealsBatchRequest;
import com.tradeiq.connector.dto.DealsBatchResponse;
import com.tradeiq.connector.dto.PositionRequest;
import com.tradeiq.connector.dto.PositionsSnapshotRequest;
import com.tradeiq.connector.dto.SyncConfigResponse;
import com.tradeiq.connector.entity.AccountConnection;
import com.tradeiq.connector.entity.ConnectorDeal;
import com.tradeiq.connector.entity.ConnectorOrder;
import com.tradeiq.connector.entity.ConnectorPosition;
import com.tradeiq.connector.entity.SyncJob;
import com.tradeiq.connector.repository.AccountConnectionRepository;
import com.tradeiq.connector.repository.ConnectorDealRepository;
import com.tradeiq.connector.repository.ConnectorOrderRepository;
import com.tradeiq.connector.repository.ConnectorPositionRepository;
import com.tradeiq.connector.repository.SyncJobRepository;
import com.tradeiq.trade.entity.Trade;
import com.tradeiq.trade.entity.TradeSide;
import com.tradeiq.trade.entity.TradeSource;
import com.tradeiq.trade.repository.TradeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ConnectorService {

    private static final int OVERLAP_SECONDS = 120;
    private static final int INITIAL_LOOKBACK_DAYS = 30;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountService accountService;
    private final AccountConnectionRepository connectionRepository;
    private final SyncJobRepository syncJobRepository;
    private final ConnectorDealRepository dealRepository;
    private final ConnectorOrderRepository orderRepository;
    private final ConnectorPositionRepository positionRepository;
    private final TradeRepository tradeRepository;

    @Transactional
    public ConnectorRegisterResponse register(Long userId, Long accountId) {
        TradingAccount account = accountService.getOwnedActiveAccount(userId, accountId);
        if (account.getPlatform() != AccountPlatform.MT5) {
            throw new BadRequestException("Only MT5 accounts can register a connector");
        }

        Instant now = Instant.now();
        String token = generateToken();
        AccountConnection connection = connectionRepository.findByTradingAccountId(accountId)
                .orElseGet(() -> new AccountConnection(account, hashToken(token), now));
        if (connection.getId() != null) {
            connection.setTokenHash(hashToken(token));
            connection.setRevokedAt(null);
        }
        connection = connectionRepository.save(connection);

        AccountConnection savedConnection = connection;
        SyncJob job = syncJobRepository.findByConnectionId(connection.getId())
                .orElseGet(() -> new SyncJob(savedConnection, now));
        syncJobRepository.save(job);

        return new ConnectorRegisterResponse(
                connection.getId(),
                token,
                connection.getCreatedAt(),
                account.getId(),
                account.getAccountLogin(),
                account.getServer()
        );
    }

    @Transactional
    public void revoke(Long userId, Long connectionId) {
        AccountConnection connection = connectionRepository.findByIdAndTradingAccountUserId(connectionId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Connector connection not found"));
        if (connection.getRevokedAt() == null) {
            connection.setRevokedAt(Instant.now());
        }
    }

    @Transactional
    public void heartbeat(String token) {
        authenticate(token).setLastSeenAt(Instant.now());
    }

    @Transactional
    public void updateAccountSnapshot(String token, AccountSnapshotRequest request) {
        AccountConnection connection = authenticate(token);
        TradingAccount account = connection.getTradingAccount();
        if (!account.getAccountLogin().trim().equals(request.accountLogin().trim())
                || !account.getServer().trim().equalsIgnoreCase(request.server().trim())) {
            throw new BadRequestException("MT5 terminal account does not match the registered trading account");
        }
        account.setBalance(request.balance());
        account.setEquity(request.equity());
        account.setCurrency(request.currency().trim().toUpperCase(Locale.ROOT));
        connection.setLastSeenAt(Instant.now());
    }

    @Transactional
    public DealsBatchResponse ingestDeals(String token, DealsBatchRequest request) {
        AccountConnection connection = authenticate(token);
        Instant now = Instant.now();
        if (request.windowEnd().isAfter(now.plusSeconds(300))) {
            throw new BadRequestException("Sync window cannot end more than five minutes in the future");
        }
        SyncJob job = syncJobRepository.findByConnectionId(connection.getId())
                .orElseGet(() -> new SyncJob(connection, now));
        job.setLastStartedAt(now);
        job.setLastStatus("RUNNING");
        job.setUpdatedAt(now);

        int accepted = 0;
        int duplicates = 0;
        Set<Long> affectedPositions = new HashSet<>();
        for (DealRequest deal : request.deals()) {
            validateSide(deal.side());
            validateEntryType(deal.entryType());
            if (deal.dealTime().isAfter(now.plusSeconds(300))) {
                throw new BadRequestException("Deal time cannot be more than five minutes in the future");
            }
            String symbol = deal.symbol().trim().toUpperCase(Locale.ROOT);
            if (dealRepository.existsByConnectionIdAndTicket(connection.getId(), deal.ticket())) {
                duplicates++;
                continue;
            }

            String side = deal.side().trim().toUpperCase(Locale.ROOT);
            String entryType = deal.entryType().trim().toUpperCase(Locale.ROOT);
            ConnectorDeal savedDeal = dealRepository.save(new ConnectorDeal(
                    connection, deal.ticket(), deal.orderTicket(), deal.positionId(), symbol, side,
                    entryType, deal.volume(), deal.price(), deal.dealTime(), deal.profit(),
                    deal.commission(), deal.swap(), deal.comment()
            ));
            upsertOrder(connection, savedDeal);
            affectedPositions.add(deal.positionId());
            accepted++;
        }

        for (Long positionId : affectedPositions) {
            normalizePosition(connection, positionId);
        }

        Instant cursor = max(job.getCursorTime(), request.windowEnd());
        cursor = max(cursor, dealRepository.findFirstByConnectionIdOrderByDealTimeDesc(connection.getId())
                .map(ConnectorDeal::getDealTime).orElse(null));
        job.setCursorTime(cursor);
        job.setLastCompletedAt(now);
        job.setLastStatus("SUCCESS");
        job.setUpdatedAt(now);
        connection.setLastSeenAt(now);
        syncJobRepository.save(job);
        return new DealsBatchResponse(accepted, duplicates, cursor);
    }

    @Transactional
    public int replacePositions(String token, PositionsSnapshotRequest request) {
        AccountConnection connection = authenticate(token);
        Set<Long> tickets = new HashSet<>();
        List<ConnectorPosition> positions = new ArrayList<>();
        for (PositionRequest position : request.positions()) {
            validateSide(position.side());
            if (!tickets.add(position.ticket())) {
                throw new BadRequestException("Position snapshot contains duplicate tickets");
            }
            positions.add(new ConnectorPosition(
                    connection, position.ticket(), position.positionId(),
                    position.symbol().trim().toUpperCase(Locale.ROOT),
                    position.side().trim().toUpperCase(Locale.ROOT), position.volume(),
                    position.priceOpen(), position.priceCurrent(), position.profit(), position.swap(),
                    position.openedAt(), position.updatedAt()
            ));
        }
        positionRepository.deleteAllByConnectionId(connection.getId());
        positionRepository.saveAll(positions);
        connection.setLastSeenAt(Instant.now());
        return positions.size();
    }

    @Transactional(readOnly = true)
    public SyncConfigResponse getSyncConfig(String token) {
        AccountConnection connection = authenticate(token);
        Instant now = Instant.now();
        Instant cursor = syncJobRepository.findByConnectionId(connection.getId())
                .map(SyncJob::getCursorTime).orElse(null);
        Instant replayFrom = cursor == null
                ? now.minus(INITIAL_LOOKBACK_DAYS, ChronoUnit.DAYS)
                : cursor.minus(OVERLAP_SECONDS, ChronoUnit.SECONDS);
        TradingAccount account = connection.getTradingAccount();
        return new SyncConfigResponse(
                cursor,
                replayFrom,
                now,
                OVERLAP_SECONDS,
                account.getId(),
                account.getAccountLogin(),
                account.getServer()
        );
    }

    private AccountConnection authenticate(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Connector token is required");
        }
        AccountConnection connection = connectionRepository
                .findByTokenHashAndRevokedAtIsNull(hashToken(token))
                .orElseThrow(() -> new UnauthorizedException("Invalid or revoked connector token"));
        if (connection.getTradingAccount().getStatus() != AccountStatus.ACTIVE) {
            throw new UnauthorizedException("Trading account is disconnected");
        }
        return connection;
    }

    private void upsertOrder(AccountConnection connection, ConnectorDeal deal) {
        ConnectorOrder order = orderRepository
                .findByConnectionIdAndTicket(connection.getId(), deal.getOrderTicket())
                .orElseGet(() -> new ConnectorOrder(
                        connection, deal.getOrderTicket(), deal.getSymbol(), deal.getSide(),
                        deal.getVolume(), deal.getPrice(), deal.getDealTime()
                ));
        if (order.getId() != null) {
            BigDecimal combinedVolume = order.getVolume().add(deal.getVolume());
            order.setPrice(order.getPrice().multiply(order.getVolume())
                    .add(deal.getPrice().multiply(deal.getVolume()))
                    .divide(combinedVolume, 6, java.math.RoundingMode.HALF_UP));
            order.setVolume(combinedVolume);
        }
        order.setSymbol(deal.getSymbol());
        order.setSide(deal.getSide());
        if (deal.getDealTime().isAfter(order.getUpdatedAt())) {
            order.setUpdatedAt(deal.getDealTime());
        }
        orderRepository.save(order);
    }

    private void normalizePosition(AccountConnection connection, Long positionId) {
        List<ConnectorDeal> deals = dealRepository.findAllByConnectionIdAndPositionIdOrderByDealTimeAscTicketAsc(
                connection.getId(), positionId
        );
        PositionState state = new PositionState();
        for (ConnectorDeal deal : deals) {
            BigDecimal dealVolume = deal.getVolume();
            TradeSide dealSide = TradeSide.valueOf(deal.getSide());
            boolean isOpening = "IN".equals(deal.getEntryType());

            if (state.volume.signum() == 0) {
                if (!"OUT".equals(deal.getEntryType()) && !"OUT_BY".equals(deal.getEntryType())) {
                    state.open(deal, dealSide, dealVolume);
                }
                continue;
            }
            if (state.volume.signum() > 0 && isOpening && state.side == dealSide) {
                state.add(deal, dealVolume);
                continue;
            }

            BigDecimal closedVolume = dealVolume.min(state.volume);
            if (closedVolume.signum() > 0) {
                saveNormalizedTrade(connection, positionId, deal, state, closedVolume, dealVolume);
                state.close(closedVolume);
            }

            BigDecimal remainingVolume = dealVolume.subtract(closedVolume);
            if (remainingVolume.signum() > 0
                    && !"OUT".equals(deal.getEntryType())
                    && !"OUT_BY".equals(deal.getEntryType())) {
                state.open(deal, dealSide, remainingVolume);
            }
        }
    }

    private void saveNormalizedTrade(
            AccountConnection connection,
            Long positionId,
            ConnectorDeal closingDeal,
            PositionState state,
            BigDecimal closedVolume,
            BigDecimal dealVolume
    ) {
        BigDecimal proportion = closedVolume.divide(dealVolume, 12, java.math.RoundingMode.HALF_UP);
        BigDecimal allocatedOpeningCommission = state.openCommission
                .multiply(closedVolume)
                .divide(state.volume, 12, java.math.RoundingMode.HALF_UP);
        BigDecimal commission = allocatedOpeningCommission
                .add(closingDeal.getCommission().multiply(proportion))
                .negate();
        BigDecimal swap = closingDeal.getSwap().multiply(proportion);
        String externalId = "mt5-position-" + positionId + "-deal-" + closingDeal.getTicket();
        Trade trade = tradeRepository.findByAccount_IdAndSourceAndExternalId(
                connection.getTradingAccount().getId(), TradeSource.MT5, externalId
        ).orElseGet(() -> new Trade(
                connection.getTradingAccount().getUser(),
                connection.getTradingAccount(),
                closingDeal.getSymbol(),
                state.side,
                com.tradeiq.trade.entity.TradeStatus.CLOSED,
                TradeSource.MT5,
                closedVolume,
                state.averagePrice,
                closingDeal.getPrice(),
                state.openedAt,
                closingDeal.getDealTime(),
                closingDeal.getProfit(),
                commission,
                swap,
                "MT5 position " + positionId + ", closing deal " + closingDeal.getTicket()
        ));
        trade.setExternalId(externalId);
        trade.updateFromSync(
                state.side, closedVolume, state.averagePrice, closingDeal.getPrice(),
                state.openedAt, closingDeal.getDealTime(), closingDeal.getProfit(),
                commission, swap, "MT5 position " + positionId + ", closing deal " + closingDeal.getTicket()
        );
        tradeRepository.save(trade);
    }

    private static void validateSide(String side) {
        if (side == null || !(side.equalsIgnoreCase("BUY") || side.equalsIgnoreCase("SELL"))) {
            throw new BadRequestException("Side must be BUY or SELL");
        }
    }

    private static void validateEntryType(String entryType) {
        if (entryType == null || !Set.of("IN", "OUT", "INOUT", "OUT_BY")
                .contains(entryType.toUpperCase(Locale.ROOT))) {
            throw new BadRequestException("Entry type must be IN, OUT, INOUT, or OUT_BY");
        }
    }

    private static Instant max(Instant first, Instant second) {
        if (first == null) {
            return second;
        }
        return second == null || first.isAfter(second) ? first : second;
    }

    private static String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static class PositionState {
        private TradeSide side;
        private BigDecimal volume = BigDecimal.ZERO;
        private BigDecimal averagePrice = BigDecimal.ZERO;
        private BigDecimal openCommission = BigDecimal.ZERO;
        private Instant openedAt;

        private void open(ConnectorDeal deal, TradeSide newSide, BigDecimal newVolume) {
            side = newSide;
            volume = newVolume;
            averagePrice = deal.getPrice();
            openCommission = deal.getCommission()
                    .multiply(newVolume)
                    .divide(deal.getVolume(), 12, java.math.RoundingMode.HALF_UP);
            openedAt = deal.getDealTime();
        }

        private void add(ConnectorDeal deal, BigDecimal newVolume) {
            BigDecimal totalVolume = volume.add(newVolume);
            averagePrice = averagePrice.multiply(volume)
                    .add(deal.getPrice().multiply(newVolume))
                    .divide(totalVolume, 12, java.math.RoundingMode.HALF_UP);
            openCommission = openCommission.add(deal.getCommission()
                    .multiply(newVolume)
                    .divide(deal.getVolume(), 12, java.math.RoundingMode.HALF_UP));
            volume = totalVolume;
        }

        private void close(BigDecimal closedVolume) {
            BigDecimal allocated = openCommission.multiply(closedVolume)
                    .divide(volume, 12, java.math.RoundingMode.HALF_UP);
            openCommission = openCommission.subtract(allocated);
            volume = volume.subtract(closedVolume);
            if (volume.signum() == 0) {
                side = null;
                averagePrice = BigDecimal.ZERO;
                openCommission = BigDecimal.ZERO;
                openedAt = null;
            }
        }
    }
}
