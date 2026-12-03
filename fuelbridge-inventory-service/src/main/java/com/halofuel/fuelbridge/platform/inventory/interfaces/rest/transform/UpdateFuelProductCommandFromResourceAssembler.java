package com.halofuel.fuelbridge.platform.inventory.interfaces.rest.transform;

import com.halofuel.fuelbridge.platform.inventory.domain.model.commands.UpdateFuelProductCommand;
import com.halofuel.fuelbridge.platform.inventory.interfaces.rest.resources.UpdateFuelProductResource;

public class UpdateFuelProductCommandFromResourceAssembler {
    public static UpdateFuelProductCommand toCommandFromResource(Long id, UpdateFuelProductResource resource,
                                                                  Long authenticatedProviderId) {
        return new UpdateFuelProductCommand(id, resource.name(), resource.fuelType(), resource.pricePerUnit(), resource.unit(),
                resource.availableStock(), resource.capacity(), resource.active(), authenticatedProviderId);
    }
}
