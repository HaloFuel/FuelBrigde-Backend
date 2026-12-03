package com.halofuel.fuelbridge.platform.inventory.domain.model.queries;

public record GetProviderInventoryProductByIdQuery(Long fuelProductId, Long authenticatedProviderId) {}
