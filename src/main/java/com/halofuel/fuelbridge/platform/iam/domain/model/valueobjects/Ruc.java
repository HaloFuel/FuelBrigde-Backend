package com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects;

/**
 * Ruc
 *
 * The single rule that normalises a company RUC (tax id) before it is checked for uniqueness or stored,
 * shared by the buyer and the provider company aggregates. Surrounding whitespace is not part of the
 * identifier: without this, " 20880000001 " would not match "20880000001" and the uniqueness checks
 * (and the unique column) could be sidestepped, or fail with a column-length error.
 */
public final class Ruc {

    private Ruc() {
    }

    /** Returns the RUC without surrounding whitespace; null stays null so that required-field handling is unchanged. */
    public static String normalize(String ruc) {
        return ruc == null ? null : ruc.strip();
    }
}
