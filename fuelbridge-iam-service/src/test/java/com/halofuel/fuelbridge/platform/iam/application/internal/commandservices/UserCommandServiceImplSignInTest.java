package com.halofuel.fuelbridge.platform.iam.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.iam.application.commandservices.UserCommandService;
import com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.hashing.HashingService;
import com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.tokens.TokenService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.SignInCommand;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.RoleRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A failed sign-in has one single outcome, whatever the cause, so the response cannot tell which one it was. */
class UserCommandServiceImplSignInTest {

    private UserRepository userRepository;
    private HashingService hashingService;
    private TokenService tokenService;
    private UserCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        hashingService = mock(HashingService.class);
        tokenService = mock(TokenService.class);
        service = new UserCommandServiceImpl(userRepository, hashingService, tokenService, mock(RoleRepository.class));
    }

    private ApplicationError failureOf(Result<?, ApplicationError> result) {
        assertThat(result.isFailure()).isTrue();
        return ((Result.Failure<?, ApplicationError>) result).error();
    }

    @Test
    void anUnknownUserAndAWrongPasswordFailWithTheSameError() {
        when(userRepository.findByUsername("nadie@empresa.example")).thenReturn(Optional.empty());
        var stored = new User("existe@empresa.example", "hash");
        when(userRepository.findByUsername("existe@empresa.example")).thenReturn(Optional.of(stored));
        when(hashingService.matches("incorrecta", "hash")).thenReturn(false);

        var unknownUser = failureOf(service.handle(new SignInCommand("nadie@empresa.example", "cualquiera")));
        var wrongPassword = failureOf(service.handle(new SignInCommand("existe@empresa.example", "incorrecta")));

        assertThat(unknownUser).isEqualTo(wrongPassword).isEqualTo(UserCommandService.invalidCredentials());
        assertThat(unknownUser.code()).isEqualTo(UserCommandService.INVALID_CREDENTIALS);
        assertThat(unknownUser.toString()).doesNotContain("nadie@empresa.example", "existe@empresa.example");
    }

    @Test
    void validCredentialsStillIssueAToken() {
        var stored = new User("existe@empresa.example", "hash");
        when(userRepository.findByUsername("existe@empresa.example")).thenReturn(Optional.of(stored));
        when(hashingService.matches("correcta", "hash")).thenReturn(true);
        when(tokenService.generateToken("existe@empresa.example", java.util.List.of(), null, null)).thenReturn("jwt");

        var result = service.handle(new SignInCommand("existe@empresa.example", "correcta"));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.toOptional().orElseThrow().getRight()).isEqualTo("jwt");
        verify(tokenService).generateToken("existe@empresa.example", java.util.List.of(), null, null);
    }
}
