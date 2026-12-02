@TS-02 @IAM
Feature: Password Recovery and Reset
  As a user who forgot the password
  I want to request a reset token and choose a new password with it
  So that I can sign in again

  # Coverage map for TS-02 (Recuperar contraseña):
  #   Scenario 1 (solicitud válida)     -> "Requesting a password reset succeeds": the token is handed to the notifier,
  #                                        valid one hour, and the HTTP response does not carry it
  #   Scenario 2 (correo inexistente)   -> "...for an unknown user answers exactly like for a known one": DIFFERS from the TS,
  #                                        which says 404; the answer is the same 200 so accounts cannot be enumerated
  #   Scenario 3 (error en el envío)    -> "A failure while sending the reset message returns 500..."
  # The production notifier only logs the token for now; these scenarios use a recording test adapter.

  # TS-02 · Scenario 1: Solicitud válida
  Scenario: Requesting a password reset succeeds
    Given a registered user with password "ClaveAntigua!1"
    When the user requests a password reset by username
    Then the password reset response status code should be 200
    And the reset token should have been handed to the notifier for the user, valid for one hour
    And the response should not contain the reset token
    And the reset token should be stored only as a hash

  Scenario: Requesting a password reset by email field succeeds
    Given a registered user with password "ClaveAntigua!1"
    When the user requests a password reset by email
    Then the password reset response status code should be 200
    And the reset token should have been handed to the notifier for the user, valid for one hour
    And the response should not contain the reset token

  # TS-02 · Scenario 2: Correo inexistente (the TS asks for 404; the response is the same as for a known account)
  Scenario: Requesting a password reset for an unknown user answers exactly like for a known one and sends nothing
    Given a registered user with password "ClaveAntigua!1"
    When the user requests a password reset by username
    And someone requests a password reset for "nadie@desconocido.pe"
    Then the password reset response status code should be 200
    And both password reset responses should be identical in content type and body
    And no reset message should have been sent to "nadie@desconocido.pe"

  # TS-02 · Scenario 3: Error en el envío del correo. The failure is injected in the notifier, after the user was
  # found and the token created: the message could not be delivered.
  Scenario: A failure while sending the reset message returns 500 without revealing the real error
    Given a user whose password reset message cannot be delivered
    When the user attempts to request a password reset
    Then the unexpected-failure response status code should be 500
    And the unexpected-failure response should be generic and hide the real error
    And the real error should have been logged
    And no reset token should remain stored for that user

  Scenario: Resetting the password with a valid token succeeds
    Given a registered user with password "ClaveAntigua!1"
    And the user requested a password reset
    When the user resets the password to "NuevaClave!2026" with that token
    Then the password reset response status code should be 200
    And the user can sign in with "NuevaClave!2026"
    And the user cannot sign in with "ClaveAntigua!1"
    And the reset token should be marked as used

  Scenario: Resetting the password with an expired token is rejected
    Given a registered user with password "ClaveAntigua!1"
    And the user has an expired reset token
    When the user resets the password to "NuevaClave!2026" with that token
    Then the password reset response status code should be 400
    And the user can sign in with "ClaveAntigua!1"

  Scenario: Resetting the password with an already used token is rejected
    Given a registered user with password "ClaveAntigua!1"
    And the user requested a password reset
    And the user already reset the password to "NuevaClave!2026" with that token
    When the user resets the password to "OtraClave!2027" with that token
    Then the password reset response status code should be 400
    And the user can sign in with "NuevaClave!2026"

  Scenario: Resetting the password with an unknown token is rejected
    When someone resets the password to "NuevaClave!2026" with token "00000000-0000-0000-0000-000000000000"
    Then the password reset response status code should be 400

  Scenario: A weak new password is rejected and the token stays usable
    Given a registered user with password "ClaveAntigua!1"
    And the user requested a password reset
    When the user resets the password to "corta" with that token
    Then the password reset response status code should be 400
    And the user can sign in with "ClaveAntigua!1"
    And the reset token should not be marked as used

  Scenario: A new request supersedes the previous reset token
    Given a registered user with password "ClaveAntigua!1"
    And the user requested a password reset
    And the user requested a password reset again
    When the user resets the password to "NuevaClave!2026" with the first token
    Then the password reset response status code should be 400
