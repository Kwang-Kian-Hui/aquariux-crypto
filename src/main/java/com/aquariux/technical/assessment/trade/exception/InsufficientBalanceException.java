package com.aquariux.technical.assessment.trade.exception;

import org.springframework.http.HttpStatus;

public class InsufficientBalanceException extends HttpException {
    public InsufficientBalanceException(String tradeType, String pairName) {
        super("INSUFFICIENT_BALANCE", HttpStatus.BAD_REQUEST,
                "Insufficient wallet balance to %s %s".formatted(tradeType, pairName));
    }
}
