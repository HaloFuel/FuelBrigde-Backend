package com.halofuel.fuelbridge.platform.iam.domain.model.commands;

import java.util.List;

public record UpdateProviderCompanyCommand(
        Long providerId,
        String name,
        String ruc,
        Double rating,
        String address,
        String phone,
        List<String> fuelTypesOffered,
        String description) {
}
