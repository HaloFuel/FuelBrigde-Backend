package com.halofuel.fuelbridge.platform.iam.interfaces.rest.transform;

import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources.CreateBuyerCompanyResource;

public final class UpdateBuyerCompanyCommandFromResourceAssembler {

    private UpdateBuyerCompanyCommandFromResourceAssembler() {
    }

    public static UpdateBuyerCompanyCommand toCommandFromResource(Long companyId, CreateBuyerCompanyResource resource) {
        return new UpdateBuyerCompanyCommand(companyId, resource.name(), resource.ruc(), resource.sector(),
                resource.address(), resource.contactEmail(), resource.phone());
    }
}
