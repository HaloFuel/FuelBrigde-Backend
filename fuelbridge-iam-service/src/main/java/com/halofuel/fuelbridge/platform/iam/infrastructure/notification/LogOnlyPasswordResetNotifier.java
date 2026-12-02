package com.halofuel.fuelbridge.platform.iam.infrastructure.notification;

import com.halofuel.fuelbridge.platform.iam.application.outboundservices.PasswordResetNotifier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * TEMPORARY adapter: it does NOT send any email. It only writes the token to the INFO log so the flow can be
 * followed until a real mail provider exists. Replace it by an adapter that implements
 * {@link PasswordResetNotifier} with real delivery; nothing else needs to change.
 *
 * <p>Writing a live reset token to a log is acceptable only here, as a stand-in: anyone who can read the log can
 * reset that account's password, so this adapter must not run where the logs are not trusted.
 */
@Slf4j
@Component
public class LogOnlyPasswordResetNotifier implements PasswordResetNotifier {

    @Override
    public void sendResetToken(String recipient, String token, Instant expiresAt) {
        log.info("Password reset token for {} (NOT sent by email, log-only adapter): token={} expiresAt={}",
                recipient, token, expiresAt);
    }
}
