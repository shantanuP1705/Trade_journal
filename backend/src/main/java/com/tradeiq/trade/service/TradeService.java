package com.tradeiq.trade.service;

import com.tradeiq.account.entity.TradingAccount;
import com.tradeiq.account.service.AccountService;
import com.tradeiq.analytics.entity.Strategy;
import com.tradeiq.analytics.repository.StrategyRepository;
import com.tradeiq.common.exception.BadRequestException;
import com.tradeiq.common.exception.ResourceNotFoundException;
import com.tradeiq.common.response.PagedResponse;
import com.tradeiq.trade.dto.TradeFilter;
import com.tradeiq.trade.dto.TradeRequest;
import com.tradeiq.trade.dto.TradeResponse;
import com.tradeiq.trade.entity.Trade;
import com.tradeiq.trade.entity.TradeSide;
import com.tradeiq.trade.entity.TradeSource;
import com.tradeiq.trade.entity.TradeStatus;
import com.tradeiq.trade.repository.TradeRepository;
import com.tradeiq.trade.repository.TradeSpecifications;
import com.tradeiq.user.entity.User;
import com.tradeiq.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class TradeService {

    private static final int MAX_PAGE_SIZE = 100;

    private final TradeRepository tradeRepository;
    private final AccountService accountService;
    private final UserService userService;
    private final TradeMapper tradeMapper;
    private final StrategyRepository strategyRepository;

    @Transactional
    public TradeResponse createTrade(Long userId, TradeRequest request) {
        return createTradeWithSource(userId, request, TradeSource.MANUAL);
    }

    @Transactional(readOnly = true)
    public PagedResponse<TradeResponse> listTrades(Long userId, TradeFilter filter, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.desc("entryTime"), Sort.Order.desc("id"))
        );

        Page<TradeResponse> result = tradeRepository
                .findAll(TradeSpecifications.withFilter(userId, filter), pageable)
                .map(tradeMapper::toResponse);
        return PagedResponse.from(result);
    }

    @Transactional(readOnly = true)
    public TradeResponse getTrade(Long userId, Long tradeId) {
        return tradeMapper.toResponse(findOwnedTrade(userId, tradeId));
    }

    @Transactional
    public TradeResponse updateTrade(Long userId, Long tradeId, TradeRequest request) {
        Trade existing = findOwnedTrade(userId, tradeId);
        if (existing.getSource() == TradeSource.MT5) {
            throw new BadRequestException("Synchronized MT5 trades cannot be edited manually");
        }

        TradingAccount account = accountService.getOwnedActiveAccount(userId, request.accountId());
        ValidatedTradeFields validated = validateAndNormalize(request);

        existing.setAccount(account);
        existing.setSymbol(validated.symbol());
        existing.setSide(request.side());
        existing.setStatus(validated.status());
        existing.setVolume(request.volume());
        existing.setEntryPrice(request.entryPrice());
        existing.setExitPrice(request.exitPrice());
        existing.setEntryTime(request.entryTime());
        existing.setExitTime(request.exitTime());
        existing.setProfit(validated.profit());
        existing.setCommission(validated.commission());
        existing.setSwap(validated.swap());
        existing.setNotes(validated.notes());
        existing.setMae(request.mae());
        existing.setMfe(request.mfe());
        existing.setRMultiple(request.rMultiple());
        existing.setStrategy(resolveStrategy(userId, request.strategy()));

        return tradeMapper.toResponse(tradeRepository.save(existing));
    }

    @Transactional
    public void deleteTrade(Long userId, Long tradeId) {
        Trade existing = findOwnedTrade(userId, tradeId);
        if (existing.getSource() == TradeSource.MT5) {
            throw new BadRequestException("Synchronized MT5 trades cannot be deleted manually");
        }
        tradeRepository.delete(existing);
    }

    @Transactional(readOnly = true)
    public String exportCsv(Long userId, TradeFilter filter) {
        List<Trade> trades = tradeRepository.findAll(
                TradeSpecifications.withFilter(userId, filter),
                Sort.by(Sort.Order.desc("entryTime"), Sort.Order.desc("id"))
        );

        StringBuilder sb = new StringBuilder();
        sb.append("id,accountId,symbol,side,status,source,volume,entryPrice,exitPrice,entryTime,exitTime,profit,commission,swap,netProfit,notes\n");
        for (Trade t : trades) {
            sb.append(t.getId()).append(',')
                    .append(t.getAccount().getId()).append(',')
                    .append(escapeCsv(t.getSymbol())).append(',')
                    .append(t.getSide()).append(',')
                    .append(t.getStatus()).append(',')
                    .append(t.getSource()).append(',')
                    .append(t.getVolume()).append(',')
                    .append(t.getEntryPrice()).append(',')
                    .append(t.getExitPrice() != null ? t.getExitPrice() : "").append(',')
                    .append(t.getEntryTime()).append(',')
                    .append(t.getExitTime() != null ? t.getExitTime() : "").append(',')
                    .append(t.getProfit()).append(',')
                    .append(t.getCommission()).append(',')
                    .append(t.getSwap()).append(',')
                    .append(t.calculateNetProfit()).append(',')
                    .append(escapeCsv(t.getNotes()))
                    .append('\n');
        }
        return sb.toString();
    }

    @Transactional
    public List<TradeResponse> importCsv(Long userId, Long accountId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("CSV file is empty");
        }
        accountService.getOwnedActiveAccount(userId, accountId);

        List<TradeResponse> imported = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                throw new BadRequestException("CSV file has no header row");
            }

            String line;
            int rowNumber = 1;
            while ((line = reader.readLine()) != null) {
                rowNumber++;
                if (line.isBlank()) {
                    continue;
                }
                TradeRequest request = parseCsvRow(accountId, line, rowNumber);
                imported.add(createTradeWithSource(userId, request, TradeSource.CSV));
            }
        } catch (IOException ex) {
            throw new BadRequestException("Failed to read CSV file");
        }
        return imported;
    }

    private TradeResponse createTradeWithSource(Long userId, TradeRequest request, TradeSource source) {
        User user = userService.getActiveUserById(userId);
        TradingAccount account = accountService.getOwnedActiveAccount(userId, request.accountId());
        ValidatedTradeFields validated = validateAndNormalize(request);

        Trade trade = new Trade(
                user,
                account,
                validated.symbol(),
                request.side(),
                validated.status(),
                source,
                request.volume(),
                request.entryPrice(),
                request.exitPrice(),
                request.entryTime(),
                request.exitTime(),
                validated.profit(),
                validated.commission(),
                validated.swap(),
                validated.notes()
        );
        trade.setMae(request.mae());
        trade.setMfe(request.mfe());
        trade.setRMultiple(request.rMultiple());
        trade.setStrategy(resolveStrategy(userId, request.strategy()));
        return tradeMapper.toResponse(tradeRepository.save(trade));
    }

    private Trade findOwnedTrade(Long userId, Long tradeId) {
        return tradeRepository.findByIdAndUserId(tradeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Trade not found"));
    }

    private Strategy resolveStrategy(Long userId, String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String normalized = name.trim();
        return strategyRepository.findByUserIdAndNameIgnoreCase(userId, normalized)
                .orElseGet(() -> strategyRepository.save(new Strategy(
                        userService.getActiveUserById(userId), normalized, null)));
    }

    private static ValidatedTradeFields validateAndNormalize(TradeRequest request) {
        String symbol = request.symbol().trim().toUpperCase(Locale.ROOT);
        if (symbol.isEmpty()) {
            throw new BadRequestException("Symbol cannot be empty");
        }

        boolean hasExitPrice = request.exitPrice() != null;
        boolean hasExitTime = request.exitTime() != null;
        if (hasExitPrice != hasExitTime) {
            throw new BadRequestException("Closed trades require both exitPrice and exitTime");
        }

        TradeStatus status = hasExitPrice ? TradeStatus.CLOSED : TradeStatus.OPEN;
        if (hasExitTime && request.exitTime().isBefore(request.entryTime())) {
            throw new BadRequestException("Exit time cannot precede entry time");
        }

        BigDecimal profit = request.profit() != null ? request.profit() : BigDecimal.ZERO;
        BigDecimal commission = request.commission() != null ? request.commission() : BigDecimal.ZERO;
        BigDecimal swap = request.swap() != null ? request.swap() : BigDecimal.ZERO;
        String notes = request.notes() != null && !request.notes().isBlank() ? request.notes().trim() : null;

        return new ValidatedTradeFields(symbol, status, profit, commission, swap, notes);
    }

    private static TradeRequest parseCsvRow(Long accountId, String line, int rowNumber) {
        // Expected columns: symbol,side,volume,entryPrice,exitPrice,entryTime,exitTime,profit,commission,swap,notes
        String[] cols = line.split(",", -1);
        if (cols.length < 8) {
            throw new BadRequestException("CSV row " + rowNumber + " has fewer than 8 required columns");
        }
        try {
            String symbol = cols[0].trim();
            TradeSide side = TradeSide.valueOf(cols[1].trim().toUpperCase(Locale.ROOT));
            BigDecimal volume = new BigDecimal(cols[2].trim());
            BigDecimal entryPrice = new BigDecimal(cols[3].trim());
            BigDecimal exitPrice = cols[4].trim().isEmpty() ? null : new BigDecimal(cols[4].trim());
            Instant entryTime = Instant.parse(cols[5].trim());
            Instant exitTime = cols[6].trim().isEmpty() ? null : Instant.parse(cols[6].trim());
            BigDecimal profit = cols[7].trim().isEmpty() ? BigDecimal.ZERO : new BigDecimal(cols[7].trim());
            BigDecimal commission = cols.length > 8 && !cols[8].trim().isEmpty()
                    ? new BigDecimal(cols[8].trim()) : BigDecimal.ZERO;
            BigDecimal swap = cols.length > 9 && !cols[9].trim().isEmpty()
                    ? new BigDecimal(cols[9].trim()) : BigDecimal.ZERO;
            String notes = cols.length > 10 ? cols[10].trim() : null;

            return new TradeRequest(
                    accountId, symbol, side, volume, entryPrice, exitPrice,
                    entryTime, exitTime, profit, commission, swap, notes,
                    null, null, null, null
            );
        } catch (RuntimeException ex) {
            throw new BadRequestException("Invalid data at CSV row " + rowNumber + ": " + ex.getMessage());
        }
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        String sanitized = value.replace("\"", "\"\"");
        if (sanitized.contains(",") || sanitized.contains("\"") || sanitized.contains("\n")) {
            return "\"" + sanitized + "\"";
        }
        return sanitized;
    }

    private record ValidatedTradeFields(
            String symbol,
            TradeStatus status,
            BigDecimal profit,
            BigDecimal commission,
            BigDecimal swap,
            String notes
    ) {
    }
}
