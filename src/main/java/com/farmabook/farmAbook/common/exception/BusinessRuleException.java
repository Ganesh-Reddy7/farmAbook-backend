package com.farmabook.farmAbook.common.exception;

/** The request is understood but not possible now, e.g. an order that is already paid. Sent as 409 with the message. */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
