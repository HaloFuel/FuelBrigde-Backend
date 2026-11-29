package com.halofuel.fuelbridge.platform.iam.domain.model.commands;

public record UpdateBuyerCompanyCommand(
        Long companyId,
        String name,
        String ruc,
        String sector,
        String address,
        String contactEmail,
        String phone) {
}
