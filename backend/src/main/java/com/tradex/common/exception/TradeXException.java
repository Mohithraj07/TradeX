package com.tradex.common.exception;

import org.springframework.http.HttpStatus;

public class TradeXException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public TradeXException(String message, HttpStatus status, String code) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public TradeXException(String message, HttpStatus status) {
        this(message, status, status.name());
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
