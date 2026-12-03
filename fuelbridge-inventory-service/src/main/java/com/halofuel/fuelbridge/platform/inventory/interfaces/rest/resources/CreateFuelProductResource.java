package com.halofuel.fuelbridge.platform.inventory.interfaces.rest.resources;

import com.halofuel.fuelbridge.platform.inventory.domain.model.valueobjects.FuelType;
import io.swagger.v3.oas.annotations.media.Schema;

public record CreateFuelProductResource(String name, FuelType fuelType, Double pricePerUnit,
                                        String unit, Double availableStock, Double capacity,
                                        @Schema(description = "Optional compatibility field. Must match the authenticated provider; ownership is taken from the JWT.") Long providerId,
                                        Boolean active) {
}
