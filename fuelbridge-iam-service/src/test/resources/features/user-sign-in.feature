@TS-01 @IAM
Feature: User Sign-In
  As a developer with a registered account
  I want to sign in with my credentials
  So that I receive a JWT to call the protected endpoints

  # Coverage map for TS-01 (Endpoint: Login):
  #   Scenario 1 (autenticación exitosa)   -> this file
  #   Scenario 2 (credenciales inválidas)  -> pending: needs the 401 decision (today the endpoint answers 400/404)
  #   Scenario 3 (error interno)           -> this file (a repository failure is injected, see UnexpectedFailureSteps)

  # TS-01 · Scenario 1: Autenticación exitosa
  Scenario: Signing in with valid credentials returns 200 and a valid JWT
    Given an account for "login.exitoso.ts01" with password "Login!Clave2026"
    When the developer signs in as "login.exitoso.ts01" with password "Login!Clave2026"
    Then the sign-in response status code should be 200
    And the sign-in response should identify the account "login.exitoso.ts01" and not expose any password
    And the sign-in token should be a valid JWT issued for "login.exitoso.ts01" that has not expired
    And the sign-in token should be accepted by a protected endpoint

  # TS-01 · Scenario 3: Error interno del servidor
  # The failure is injected at UserRepository.findByUsername, the first call of the sign-in, so it comes before
  # both business rules (unknown user, wrong password): it is an infrastructure failure, not a rejection.
  Scenario: An unexpected failure while signing in returns 500 without revealing the real error
    Given an account for "login.falla.ts01" with password "Login!Clave2026"
    And the user store will fail unexpectedly when looking up "login.falla.ts01"
    When the developer attempts to sign in as "login.falla.ts01" with password "Login!Clave2026"
    Then the unexpected-failure response status code should be 500
    And the unexpected-failure response should be generic and hide the real error
    And the real error should have been logged
