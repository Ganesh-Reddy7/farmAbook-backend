package com.farmabook.farmAbook.common.exception;

/** A value that must be unique is already taken. The message is shown to the user. */
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
