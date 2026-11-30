package com.halofuel.fuelbridge.platform.iam.application.commandservices;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.User;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.SignInCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.SignUpCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateUserProfileCommand;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import org.apache.commons.lang3.tuple.ImmutablePair;

public interface UserCommandService {

    /** Code of the one error a failed sign-in answers, whatever the real cause; the REST layer maps it to 401. */
    String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";

    /**
     * The single failure of a sign-in: unknown user and wrong password are the same value on purpose, so nothing in
     * the response tells which one happened.
     */
    static ApplicationError invalidCredentials() {
        return new ApplicationError(INVALID_CREDENTIALS, "Invalid credentials", "Invalid username or password");
    }
    Result<ImmutablePair<User, String>, ApplicationError> handle(SignInCommand command);
    Result<User, ApplicationError> handle(SignUpCommand command);
    Result<User, ApplicationError> handle(UpdateUserProfileCommand command);
}
