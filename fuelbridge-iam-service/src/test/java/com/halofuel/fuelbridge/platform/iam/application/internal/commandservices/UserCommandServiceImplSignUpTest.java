package com.halofuel.fuelbridge.platform.iam.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.hashing.HashingService;
import com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.tokens.TokenService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.SignUpCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.entities.Role;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.RoleRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.Roles;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * @summary Pruebas unitarias del registro de usuarios en UserCommandServiceImpl.
 * @remarks Usa mocks de repositorios y hashing para verificar que los usernames con el prefijo reservado
 * de servicios se rechazan con un error de validación sin tocar la persistencia, y que un registro
 * normal sigue funcionando.
 * @author HaloFuel
 */
class UserCommandServiceImplSignUpTest {

    private UserRepository userRepository;
    private HashingService hashingService;
    private RoleRepository roleRepository;
    private UserCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        hashingService = mock(HashingService.class);
        roleRepository = mock(RoleRepository.class);
        service = new UserCommandServiceImpl(userRepository, hashingService, mock(TokenService.class), roleRepository);
    }

    private SignUpCommand signUp(String username) {
        return new SignUpCommand(username, "secret", List.of(), 101L, null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"fuelbridge-x", "fuelbridge-ordering-service", "FUELBRIDGE-x", "FuelBridge-x",
            "  fuelbridge-x", "\tFuelBridge-x "})
    void reservedUsernamesAreRejectedWithoutTouchingPersistence(String username) {
        var result = service.handle(signUp(username));

        assertThat(result.isFailure()).isTrue();
        var error = ((Result.Failure<User, ApplicationError>) result).error();
        assertThat(error.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(error.message()).contains("username");
        assertThat(error.details()).contains("reserved");
        verifyNoInteractions(userRepository, hashingService, roleRepository);
    }

    @Test
    void ordinaryUsernameStillRegisters() {
        var role = new Role(Role.getDefaultRole().getName());
        when(userRepository.existsByUsername("compras@costasur.example")).thenReturn(false);
        when(roleRepository.findByName(role.getName())).thenReturn(Optional.of(role));
        when(hashingService.encode("secret")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        var stored = new User("compras@costasur.example", "encoded", List.of(role), 101L, null);
        when(userRepository.findByUsername("compras@costasur.example")).thenReturn(Optional.of(stored));

        var result = service.handle(signUp("compras@costasur.example"));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.toOptional().orElseThrow().getUsername()).isEqualTo("compras@costasur.example");
        verify(userRepository).save(any(User.class));
    }

    @Test
    void usernameThatOnlyContainsThePrefixInTheMiddleStillRegisters() {
        var role = Role.getDefaultRole();
        when(userRepository.existsByUsername("my-fuelbridge-user@empresa.example")).thenReturn(false);
        when(roleRepository.findByName(role.getName())).thenReturn(Optional.of(role));
        when(hashingService.encode("secret")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findByUsername("my-fuelbridge-user@empresa.example"))
                .thenReturn(Optional.of(new User("my-fuelbridge-user@empresa.example", "encoded", List.of(role), 101L, null)));

        assertThat(service.handle(signUp("my-fuelbridge-user@empresa.example")).isSuccess()).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "no-es-un-correo", "usuario@sin-punto", "con espacio@empresa.pe", "dos@@empresa.pe",
            "@empresa.pe", "usuario@.pe"})
    void invalidUsernamesAreRejectedWithoutTouchingPersistence(String username) {
        var result = service.handle(signUp(username));

        assertThat(result.isFailure()).isTrue();
        var error = ((Result.Failure<User, ApplicationError>) result).error();
        assertThat(error.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(error.message()).contains("username");
        verifyNoInteractions(userRepository, hashingService, roleRepository);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void blankPasswordsAreRejectedWithoutTouchingPersistence(String password) {
        var result = service.handle(new SignUpCommand("sin.clave@empresa.example", password, List.of(), 101L, null));

        assertThat(result.isFailure()).isTrue();
        var error = ((Result.Failure<User, ApplicationError>) result).error();
        assertThat(error.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(error.message()).contains("password");
        assertThat(error.details()).contains("password is required");
        verifyNoInteractions(userRepository, hashingService, roleRepository);
    }

    @Test
    void everyInvalidFieldIsNamedAtOnce() {
        var result = service.handle(new SignUpCommand(null, null, List.of(), null, null));

        var error = ((Result.Failure<User, ApplicationError>) result).error();
        assertThat(error.message()).contains("username", "password");
        assertThat(error.details()).contains("username is required", "password is required");
    }

    @Test
    void unknownRoleNamesAreRejectedWithoutTheEnumTextAndWithoutTouchingPersistence() {
        for (var roles : List.of(List.of("ROLE_NOPE"), List.of("role_buyer"), List.of(""), java.util.Arrays.asList("ROLE_BUYER", null),
                List.of("ROLE_BUYER", "ROLE_ADMIN"))) {
            var result = service.handle(new SignUpCommand("rol@empresa.example", "secret", roles, 101L, null));

            assertThat(result.isFailure()).as("roles %s", roles).isTrue();
            var error = ((Result.Failure<User, ApplicationError>) result).error();
            assertThat(error.code()).isEqualTo("VALIDATION_ERROR");
            assertThat(error.message()).contains("roles");
            assertThat(error.details()).contains("ROLE_BUYER, ROLE_PROVIDER")
                    .doesNotContain("enum", "No enum constant", "com.halofuel", "Roles.");
        }
        verifyNoInteractions(userRepository, hashingService, roleRepository);
    }

    @Test
    void knownRoleNamesAreAccepted() {
        var buyer = new Role(Roles.ROLE_BUYER);
        var provider = new Role(Roles.ROLE_PROVIDER);
        when(userRepository.existsByUsername("dos.roles@empresa.example")).thenReturn(false);
        when(roleRepository.findByName(Roles.ROLE_BUYER)).thenReturn(Optional.of(buyer));
        when(roleRepository.findByName(Roles.ROLE_PROVIDER)).thenReturn(Optional.of(provider));
        when(hashingService.encode("secret")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findByUsername("dos.roles@empresa.example")).thenReturn(
                Optional.of(new User("dos.roles@empresa.example", "encoded", List.of(buyer, provider), 101L, null)));

        var result = service.handle(new SignUpCommand("dos.roles@empresa.example", "secret",
                List.of("ROLE_BUYER", "ROLE_PROVIDER"), 101L, null));

        assertThat(result.isSuccess()).isTrue();
    }
}
