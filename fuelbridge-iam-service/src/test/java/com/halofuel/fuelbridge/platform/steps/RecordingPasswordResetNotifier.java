package com.halofuel.fuelbridge.platform.steps;

import com.halofuel.fuelbridge.platform.iam.application.outboundservices.PasswordResetNotifier;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Test adapter of {@link PasswordResetNotifier}: it records every call so a scenario can check who was notified
 * with which token, and it can be armed to fail like a mail service that is down.
 */
public class RecordingPasswordResetNotifier implements PasswordResetNotifier {

    public record Sent(String recipient, String token, Instant expiresAt) {
    }

    private final List<Sent> sent = new CopyOnWriteArrayList<>();
    private volatile RuntimeException failure;

    @Override
    public void sendResetToken(String recipient, String token, Instant expiresAt) {
        if (failure != null) {
            throw failure;
        }
        sent.add(new Sent(recipient, token, expiresAt));
    }

    public List<Sent> sent() {
        return List.copyOf(sent);
    }

    public Optional<Sent> lastSentTo(String recipient) {
        return sent.reversed().stream().filter(call -> call.recipient().equals(recipient)).findFirst();
    }

    public void failWith(RuntimeException exception) {
        this.failure = exception;
    }

    public void reset() {
        sent.clear();
        failure = null;
    }
}
