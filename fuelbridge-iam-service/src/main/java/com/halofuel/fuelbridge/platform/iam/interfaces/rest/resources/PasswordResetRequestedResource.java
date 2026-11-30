package com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources;

/** Answer to a password-reset request: the same for every account, and it never carries the token. */
public record PasswordResetRequestedResource(String message) {
}
