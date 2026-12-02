package com.halofuel.fuelbridge.platform.iam.interfaces.rest.transform;

import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources.CreateProviderCompanyResource;

public final class UpdateProviderCompanyCommandFromResourceAssembler {

    private UpdateProviderCompanyCommandFromResourceAssembler() {
    }

    public static UpdateProviderCompanyCommand toCommandFromResource(Long providerId, CreateProviderCompanyResource resource) {
        return new UpdateProviderCompanyCommand(providerId, resource.name(), resource.ruc(), resource.rating(),
                resource.address(), resource.phone(), resource.fuelTypesOffered(), resource.description());
    }
}
