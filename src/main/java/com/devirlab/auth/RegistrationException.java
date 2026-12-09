package com.devirlab.auth;

/** Thrown when registration data breaks a business rule (TASK-02 registration validation). */
public class RegistrationException extends RuntimeException {

    private final String field;

    public RegistrationException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** Name of the form field that caused the error. */
    public String getField() {
        return field;
    }
}
