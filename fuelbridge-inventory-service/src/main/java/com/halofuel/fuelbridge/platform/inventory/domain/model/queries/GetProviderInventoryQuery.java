package com.halofuel.fuelbridge.platform.inventory.domain.model.queries;

/** Administrative inventory; the provider identifier must come from the authenticated identity. */
public record GetProviderInventoryQuery(Long authenticatedProviderId) {}
