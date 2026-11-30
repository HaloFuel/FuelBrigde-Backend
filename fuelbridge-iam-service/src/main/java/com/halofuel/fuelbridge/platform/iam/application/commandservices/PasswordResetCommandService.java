package com.halofuel.fuelbridge.platform.iam.application.commandservices;

import com.halofuel.fuelbridge.platform.iam.domain.model.commands.RequestPasswordResetCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.ResetPasswordCommand;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;

public interface PasswordResetCommandService {
    /**
     * Issues a reset token and hands it to the account through the notifier. It answers the same success for an
     * unknown account (nothing is stored or sent), so the outcome does not reveal whether the account exists.
     */
    Result<Void, ApplicationError> handle(RequestPasswordResetCommand command);
    Result<Void, ApplicationError> handle(ResetPasswordCommand command);
}
