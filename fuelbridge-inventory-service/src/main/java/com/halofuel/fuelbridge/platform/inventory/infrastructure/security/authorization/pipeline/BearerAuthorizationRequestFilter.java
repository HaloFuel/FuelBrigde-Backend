package com.halofuel.fuelbridge.platform.inventory.infrastructure.security.authorization.pipeline;

import com.halofuel.fuelbridge.platform.inventory.infrastructure.security.authorization.model.OwnedUserDetails;
import com.halofuel.fuelbridge.platform.inventory.infrastructure.security.authorization.model.UsernamePasswordAuthenticationTokenBuilder;
import com.halofuel.fuelbridge.platform.inventory.infrastructure.security.tokens.jwt.BearerTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
public class BearerAuthorizationRequestFilter extends OncePerRequestFilter {

    private final BearerTokenService tokenService;

    public BearerAuthorizationRequestFilter(BearerTokenService tokenService) {
        this.tokenService = tokenService;

    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        try {
            String token = tokenService.getBearerTokenFrom(request);
            if (token != null && tokenService.validateToken(token)) {
                String username = tokenService.getUsernameFromToken(token);
                var authorities = tokenService.getRolesFromToken(token).stream()
                        .map(SimpleGrantedAuthority::new).toList();
                var userDetails = new OwnedUserDetails(username, authorities,
                        tokenService.getCompanyIdFromToken(token), tokenService.getProviderIdFromToken(token));
                SecurityContextHolder.getContext().setAuthentication(
                        UsernamePasswordAuthenticationTokenBuilder.build(userDetails, request));
            }
        } catch (Exception e) {
            log.error("Cannot set user authentication: {}", e.getMessage());
        }
        filterChain.doFilter(request, response);
    }
}
