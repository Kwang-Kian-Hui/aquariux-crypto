package com.aquariux.technical.assessment.trade.exception;

import org.springframework.http.HttpStatus;

public class InvalidTradeException extends HttpException{
    public InvalidTradeException(String message) {
        super("INVALID_TRADE", HttpStatus.BAD_REQUEST, message);
    }
}
