package com.aquariux.technical.assessment.trade.dto.internal;

import java.math.BigDecimal;

public record WalletMovementDto(Long symbolId, BigDecimal amount, Direction direction) {
    public enum Direction {
        BUY, SELL
    }

    public static WalletMovementDto buy(Long symbolId, BigDecimal amount) {
        return new WalletMovementDto(symbolId, amount, Direction.BUY);
    }

    public static WalletMovementDto sell(Long symbolId, BigDecimal amount) {
        return new WalletMovementDto(symbolId, amount, Direction.SELL);
    }

    public boolean isBuy() {
        return direction == Direction.BUY;
    }
}