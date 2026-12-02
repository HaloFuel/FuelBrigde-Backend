package com.halofuel.fuelbridge.platform.iam.application.outboundservices;

import java.time.Instant;

/**
 * Outbound port through which Identity and Access hands a password-reset token to its owner. The token must reach
 * the user through this port and never through the HTTP response of the request that created it.
 *
 * <p>It receives only what is needed to notify: who, the raw token and when it stops being valid. An
 * implementation that cannot deliver the message throws; the caller does not swallow it, so the request fails
 * and the token that was just created is rolled back.
 */
public interface PasswordResetNotifier {

    /**
     * @param recipient the account's username, which is its email address
     * @param token     the raw reset token (only its hash is stored)
     * @param expiresAt when the token stops being valid
     */
    void sendResetToken(String recipient, String token, Instant expiresAt);
}
