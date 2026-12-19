package com.aquariux.technical.assessment.trade.exception;

import org.springframework.http.HttpStatus;

public class PairNotFoundException extends HttpException {

    public PairNotFoundException(String pairName) {
        super("UNSUPPORTED_PAIR", HttpStatus.BAD_REQUEST,
                "Unsupported trading pair: " + pairName);
    }
}
