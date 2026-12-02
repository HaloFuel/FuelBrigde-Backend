package com.halofuel.fuelbridge.platform.iam.interfaces.rest.transform;

import com.halofuel.fuelbridge.platform.iam.domain.model.commands.SignUpCommand;
import com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources.SignUpResource;

import java.util.List;

public final class SignUpCommandFromResourceAssembler {

    private SignUpCommandFromResourceAssembler() {
    }

    public static SignUpCommand toCommandFromResource(SignUpResource resource) {
        var roles = resource.roles() != null ? resource.roles() : List.<String>of();
        return new SignUpCommand(resource.username(), resource.password(), roles,
                resource.companyId(), resource.providerId());
    }
}
