package com.halofuel.fuelbridge.platform.inventory.infrastructure.security.tokens;

import java.util.List;

public interface TokenService {
    String generateToken(String username);
    String getUsernameFromToken(String token);
    boolean validateToken(String token);
    /** Role names carried as a claim by a user token issued by Identity & Access; empty for a service token. */
    List<String> getRolesFromToken(String token);
    /** Owning buyer company id carried as a claim by a user token; null when absent. */
    Long getCompanyIdFromToken(String token);
    /** Owning provider company id carried as a claim by a user token; null when absent. */
    Long getProviderIdFromToken(String token);
}
