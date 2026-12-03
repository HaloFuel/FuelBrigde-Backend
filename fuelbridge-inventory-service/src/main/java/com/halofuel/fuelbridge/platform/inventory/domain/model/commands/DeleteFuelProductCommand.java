package com.halofuel.fuelbridge.platform.inventory.domain.model.commands;

public record DeleteFuelProductCommand(Long fuelProductId, Long authenticatedProviderId) {
}
