package com.aquariux.technical.assessment.trade.exception;

import org.springframework.http.HttpStatus;

public class PriceUnavailableException extends HttpException {
    public PriceUnavailableException(String pairName) {
        super("PRICE_UNAVAILABLE", HttpStatus.SERVICE_UNAVAILABLE,
                "No price available for " + pairName);
    }
}
