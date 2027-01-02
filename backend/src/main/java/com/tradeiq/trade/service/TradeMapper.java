package com.tradeiq.trade.service;

import com.tradeiq.account.entity.TradingAccount;
import com.tradeiq.trade.dto.TradeResponse;
import com.tradeiq.trade.entity.Trade;
import org.springframework.stereotype.Component;

@Component
public class TradeMapper {

    public TradeResponse toResponse(Trade trade) {
        TradingAccount account = trade.getAccount();
        String accountLabel = account.getBroker() + " #" + account.getAccountLogin();
        return new TradeResponse(
                trade.getId(),
                account.getId(),
                accountLabel,
                trade.getSymbol(),
                trade.getSide(),
                trade.getStatus(),
                trade.getSource(),
                trade.getVolume(),
                trade.getEntryPrice(),
                trade.getExitPrice(),
                trade.getEntryTime(),
                trade.getExitTime(),
                trade.getProfit(),
                trade.getCommission(),
                trade.getSwap(),
                trade.calculateNetProfit(),
                trade.getNotes(),
                trade.getStrategy() == null ? null : trade.getStrategy().getName(),
                trade.getMae(),
                trade.getMfe(),
                trade.getRMultiple(),
                trade.getCreatedAt(),
                trade.getUpdatedAt()
        );
    }
}
