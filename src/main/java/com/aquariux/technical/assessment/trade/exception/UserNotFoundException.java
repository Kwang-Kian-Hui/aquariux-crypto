package com.aquariux.technical.assessment.trade.exception;

import org.springframework.http.HttpStatus;

public class UserNotFoundException extends HttpException {
    public UserNotFoundException(Long userId) {
        super("USER_NOT_FOUND", HttpStatus.NOT_FOUND,
                "User not found: " + userId);
    }
}
