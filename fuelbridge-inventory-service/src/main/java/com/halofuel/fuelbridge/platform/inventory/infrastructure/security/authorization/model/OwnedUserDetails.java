package com.halofuel.fuelbridge.platform.inventory.infrastructure.security.authorization.model;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/**
 * The authenticated principal for a request, carrying the companyId/providerId claims
 * that Identity &amp; Access embeds in a user's JWT, so a controller can check that the
 * caller owns the resource it is about to create, edit or delete without another HTTP
 * round trip back to IAM.
 */
public class OwnedUserDetails extends User {

    private final Long companyId;
    private final Long providerId;

    public OwnedUserDetails(String username, Collection<? extends GrantedAuthority> authorities,
                             Long companyId, Long providerId) {
        super(username, "", authorities);
        this.companyId = companyId;
        this.providerId = providerId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public Long getProviderId() {
        return providerId;
    }
}
