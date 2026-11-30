package com.halofuel.fuelbridge.platform.iam.domain.model.commands;

import java.util.List;

/**
 * {@code roles} are the names as the client sent them: they are checked against {@code Roles} by the command
 * service before being converted, so an unknown name is a validation error and not an enum exception.
 */
public record SignUpCommand(
        String username,
        String password,
        List<String> roles,
        Long companyId,
        Long providerId) {
}
