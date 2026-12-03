package com.halofuel.fuelbridge.platform.iam.infrastructure.authorization.sfs.configuration;

import com.halofuel.fuelbridge.platform.iam.application.queryservices.RevokedTokenQueryService;
import com.halofuel.fuelbridge.platform.iam.infrastructure.authorization.sfs.pipeline.BearerAuthorizationRequestFilter;
import com.halofuel.fuelbridge.platform.iam.infrastructure.hashing.bcrypt.BCryptHashingService;
import com.halofuel.fuelbridge.platform.iam.infrastructure.tokens.jwt.BearerTokenService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class WebSecurityConfiguration {

    private final UserDetailsService userDetailsService;
    private final BearerTokenService tokenService;
    private final BCryptHashingService hashingService;
    private final AuthenticationEntryPoint unauthorizedRequestHandler;
    private final CorsConfigurationSource corsConfigurationSource;
    private final RevokedTokenQueryService revokedTokenQueryService;

    public WebSecurityConfiguration(
            @Qualifier("defaultUserDetailsService") UserDetailsService userDetailsService,
            BearerTokenService tokenService,
            BCryptHashingService hashingService,
            AuthenticationEntryPoint unauthorizedRequestHandler,
            CorsConfigurationSource corsConfigurationSource,
            RevokedTokenQueryService revokedTokenQueryService) {
        this.userDetailsService = userDetailsService;
        this.tokenService = tokenService;
        this.hashingService = hashingService;
        this.unauthorizedRequestHandler = unauthorizedRequestHandler;
        this.corsConfigurationSource = corsConfigurationSource;
        this.revokedTokenQueryService = revokedTokenQueryService;
    }

    @Bean
    public BearerAuthorizationRequestFilter authorizationRequestFilter() {
        return new BearerAuthorizationRequestFilter(tokenService, userDetailsService, revokedTokenQueryService);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        var provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(hashingService);
        return provider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return hashingService;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.cors(configurer -> configurer.configurationSource(corsConfigurationSource));
        http.csrf(csrf -> csrf.disable())
                .exceptionHandling(ex -> ex.authenticationEntryPoint(unauthorizedRequestHandler))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Must come before the authentication/** permit-all rule below.
                        .requestMatchers(HttpMethod.POST, "/api/v1/authentication/sign-out").authenticated()
                        // Service-to-service lookup: only tokens issued to services (ROLE_SERVICE) may read it,
                        // never a user token, so one company cannot read another company's user.
                        // NOTE: an authenticated user without ROLE_SERVICE should semantically get 403, but a real
                        // server answers 401: the denial is sent to /error, that dispatch goes through this chain
                        // again without the Bearer filter (it does not filter error dispatches), anonymous, and
                        // anyRequest().authenticated() turns it into 401. MockMvc has no error dispatch and shows
                        // 403, so only a real-server test sees it (UserLookupByCompanyRealServerTest).
                        .requestMatchers(HttpMethod.GET, "/api/v1/users/company/**")
                                .hasAuthority(BearerAuthorizationRequestFilter.SERVICE_AUTHORITY)
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/buyer-companies",
                                "/api/v1/provider-companies").permitAll()
                        // Sign-up lets a new user join an existing company, so its directory (name and id,
                        // no order history) must be readable before the user has a token. The "/details"
                        // suffix is a different path segment and stays under anyRequest().authenticated().
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/buyer-companies",
                                "/api/v1/buyer-companies/*",
                                "/api/v1/provider-companies",
                                "/api/v1/provider-companies/*").permitAll()
                        .requestMatchers(
                                "/api/v1/authentication/**",
                                "/api-docs/**",
                                "/v3/api-docs/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/swagger-resources/**",
                                "/webjars/**").permitAll()
                        .anyRequest().authenticated());
        http.authenticationProvider(authenticationProvider());
        http.addFilterBefore(authorizationRequestFilter(), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
