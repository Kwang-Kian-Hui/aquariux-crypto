package com.aquariux.technical.assessment.trade.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;

@Getter
public class HttpException extends RuntimeException{
    private final String code;
    private final HttpStatus status;

    protected HttpException(String code, HttpStatus status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }
}
