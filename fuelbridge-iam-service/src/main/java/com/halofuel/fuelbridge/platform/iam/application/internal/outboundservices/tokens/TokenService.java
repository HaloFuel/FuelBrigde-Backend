package com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.tokens;

import java.util.List;

public interface TokenService {
    String generateToken(String username);
    /**
     * Igual que generateToken(username), pero además agrega el rol y la empresa del
     * usuario como claims del JWT: los microservicios que validan el token (inventory,
     * ordering, etc.) los necesitan para decidir autorización por rol y por dueño sin
     * tener que volver a consultar IAM en cada request.
     */
    String generateToken(String username, List<String> roles, Long companyId, Long providerId);
    String getUsernameFromToken(String token);
    boolean validateToken(String token);
    java.time.Instant getExpirationFromToken(String token);
}
