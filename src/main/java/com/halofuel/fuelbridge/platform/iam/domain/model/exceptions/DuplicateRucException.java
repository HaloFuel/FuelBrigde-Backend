package com.halofuel.fuelbridge.platform.iam.domain.model.exceptions;

/**
 * Raised by a company repository when saving would give two companies the same RUC, which can only
 * happen when two registrations race past the uniqueness check and the database constraint catches the
 * second one. It carries no persistence detail: the cause is kept for the server log, never for a response.
 */
public class DuplicateRucException extends RuntimeException {

    private final String ruc;

    public DuplicateRucException(String ruc, Throwable cause) {
        super("RUC " + ruc + " is already registered", cause);
        this.ruc = ruc;
    }

    public String getRuc() {
        return ruc;
    }
}
