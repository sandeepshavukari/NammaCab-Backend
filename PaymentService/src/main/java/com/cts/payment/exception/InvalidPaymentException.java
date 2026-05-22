package com.cts.payment.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class InvalidPaymentException extends RuntimeException {

    private HttpStatus httpStatus;
    private String errorCode;

    public InvalidPaymentException(String message, HttpStatus httpStatus, String errorCode) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
    }

    public InvalidPaymentException(String message, HttpStatus httpStatus) {
        this(message, httpStatus, httpStatus.name());
    }

    public InvalidPaymentException(String message) {
        super(message);
    }

}
