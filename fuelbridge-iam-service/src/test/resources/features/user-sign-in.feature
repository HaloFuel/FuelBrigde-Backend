@TS-01 @IAM
Feature: User Sign-In
  As a developer with a registered account
  I want to sign in with my credentials
  So that I receive a JWT to call the protected endpoints

  # Coverage map for TS-01 (Endpoint: Login):
  #   Scenario 1 (autenticación exitosa)   -> this file
  #   Scenario 2 (credenciales inválidas)  -> pending: needs the 401 decision (today the endpoint answers 400/404)
  #   Scenario 3 (error interno)           -> pending: needs a fault-injection scenario

  # TS-01 · Scenario 1: Autenticación exitosa
  Scenario: Signing in with valid credentials returns 200 and a valid JWT
    Given an account for "login.exitoso.ts01" with password "Login!Clave2026"
    When the developer signs in as "login.exitoso.ts01" with password "Login!Clave2026"
    Then the sign-in response status code should be 200
    And the sign-in response should identify the account "login.exitoso.ts01" and not expose any password
    And the sign-in token should be a valid JWT issued for "login.exitoso.ts01" that has not expired
    And the sign-in token should be accepted by a protected endpoint
