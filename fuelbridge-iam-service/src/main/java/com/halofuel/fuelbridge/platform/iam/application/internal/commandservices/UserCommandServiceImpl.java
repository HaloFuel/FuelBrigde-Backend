package com.halofuel.fuelbridge.platform.iam.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.iam.application.commandservices.UserCommandService;
import com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.hashing.HashingService;
import com.halofuel.fuelbridge.platform.iam.application.internal.outboundservices.tokens.TokenService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.SignInCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.SignUpCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateUserProfileCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.entities.Role;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.Roles;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.ServiceIdentity;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.RoleRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.UserRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class UserCommandServiceImpl implements UserCommandService {

    // One '@', no whitespace and a dot in the domain: the "correo válido" the sign-up Swagger asks for.
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserRepository userRepository;
    private final HashingService hashingService;
    private final TokenService tokenService;
    private final RoleRepository roleRepository;

    public UserCommandServiceImpl(UserRepository userRepository, HashingService hashingService,
            TokenService tokenService, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.hashingService = hashingService;
        this.tokenService = tokenService;
        this.roleRepository = roleRepository;
    }

    @Override
    public Result<ImmutablePair<User, String>, ApplicationError> handle(SignInCommand command) {
        var user = userRepository.findByUsername(command.username());
        if (user.isEmpty()) {
            return Result.failure(UserCommandService.invalidCredentials());
        }
        // Verify against the stored hash; hashing the input again would produce a new salt.
        if (!hashingService.matches(command.password(), user.get().getPassword())) {
            return Result.failure(UserCommandService.invalidCredentials());
        }
        // Issue a token only after credential verification succeeds.
        var roleNames = user.get().getRoles().stream().map(Role::getStringName).toList();
        var token = tokenService.generateToken(user.get().getUsername(), roleNames,
                user.get().getCompanyId(), user.get().getProviderId());
        return Result.success(ImmutablePair.of(user.get(), token));
    }

    @Override
    public Result<User, ApplicationError> handle(SignUpCommand command) {
        var invalid = validateSignUp(command);
        if (invalid != null) {
            return Result.failure(invalid);
        }
        if (userRepository.existsByUsername(command.username())) {
            return Result.failure(ApplicationError.conflict("User", "Username already exists"));
        }
        // Already validated: every name is a known role. An empty list means the default role.
        var requestedRoles = command.roles().isEmpty()
                ? List.of(Role.getDefaultRole())
                : command.roles().stream().map(Role::toRoleFromName).toList();
        // Resolve even the default role to a persisted entity so the user does not
        // reference a transient Role when its associations are saved.
        var roles = requestedRoles.stream()
                .map(role -> roleRepository.findByName(role.getName()))
                .toList();
        if (roles.stream().anyMatch(java.util.Optional::isEmpty)) {
            return Result.failure(ApplicationError.notFound("Role", "one or more role names"));
        }
        var resolvedRoles = roles.stream().map(java.util.Optional::get).toList();
        var user = new User(command.username(), hashingService.encode(command.password()),
                resolvedRoles, command.companyId(), command.providerId());
        userRepository.save(user);
        return userRepository.findByUsername(command.username())
                .<Result<User, ApplicationError>>map(Result::success)
                .orElseGet(() -> Result.failure(ApplicationError.unexpected("sign-up", "Created user could not be reloaded")));
    }

    @Override
    public Result<User, ApplicationError> handle(UpdateUserProfileCommand command) {
        var existing = userRepository.findById(command.userId());
        if (existing.isEmpty()) {
            return Result.failure(ApplicationError.notFound("User", String.valueOf(command.userId())));
        }
        var user = existing.get();
        try {
            user.updateProfile(command.fullName(), command.phone());
        } catch (IllegalArgumentException ex) {
            return Result.failure(ApplicationError.validationError("profile", ex.getMessage()));
        }
        return Result.success(userRepository.save(user));
    }

    /**
     * The checks the sign-up Swagger already promises (400: "username debe ser un correo válido; password ... no
     * pueden estar vacíos"). Every invalid field is reported at once. {@code roles} is not required: an empty list
     * means the default role, as the same Swagger states.
     */
    private static boolean isKnownRole(String name) {
        return name != null && Arrays.stream(Roles.values()).anyMatch(role -> role.name().equals(name));
    }

    private static ApplicationError validateSignUp(SignUpCommand command) {
        var fields = new ArrayList<String>();
        var reasons = new ArrayList<String>();
        var username = command.username();
        if (username == null || username.isBlank()) {
            fields.add("username");
            reasons.add("username is required");
        } else if (ServiceIdentity.isReservedUsername(username)) {
            // Reserved for service tokens: a user token with such a subject would be authenticated as a service.
            fields.add("username");
            reasons.add("Usernames starting with '" + ServiceIdentity.SUBJECT_PREFIX + "' are reserved for internal services");
        } else if (!EMAIL.matcher(username).matches()) {
            fields.add("username");
            reasons.add("username must be a valid email address, for example operaciones@minerasur.pe");
        }
        if (command.password() == null || command.password().isBlank()) {
            fields.add("password");
            reasons.add("password is required");
        }
        // Checked before converting to Roles, so an unknown name never reaches valueOf (whose message names the enum).
        if (command.roles() != null && !command.roles().stream().allMatch(UserCommandServiceImpl::isKnownRole)) {
            fields.add("roles");
            reasons.add("roles must only contain: " + String.join(", ",
                    Arrays.stream(Roles.values()).map(Roles::name).toList()));
        }
        return fields.isEmpty() ? null : ApplicationError.validationError(String.join(", ", fields), String.join("; ", reasons));
    }
}
