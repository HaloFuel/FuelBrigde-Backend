@TS-06 @IAM
Feature: User Sign-Up
  As a prospective user
  I want to register an account
  So that I can sign in and use the platform

  # Coverage map for TS-06 (Registro de usuario):
  #   Scenario 1 (registro exitoso, 201)  -> "Signing up with an ordinary username succeeds"
  #   Scenario 2 (correo ya registrado)   -> "Signing up with a username that already exists returns 409 and keeps the original account"
  #   Scenario 3 (datos inválidos, 400)   -> pending: sign-up does not validate blank or malformed fields yet
  # The reserved-prefix scenarios below are an extra rule, not part of the TS.

  Scenario: Signing up with a username that uses the reserved service prefix is rejected
    When a client signs up with username "fuelbridge-intruso" and password "Intruso!Clave2026"
    Then the sign-up response status code should be 400
    And the sign-up error should be on field "username" with message containing "reserved"
    And no user named "fuelbridge-intruso" is stored

  Scenario: Signing up with the reserved prefix in capital letters is rejected
    When a client signs up with username "FUELBRIDGE-Intruso" and password "Intruso!Clave2026"
    Then the sign-up response status code should be 400
    And no user named "FUELBRIDGE-Intruso" is stored

  Scenario: Signing up with an ordinary username succeeds
    When a client signs up with username "registro.normal.ts06" and password "Normal!Clave2026" for company 880201
    Then the sign-up response status code should be 201
    And the sign-up response should show the username "registro.normal.ts06" and company 880201
    And a user named "registro.normal.ts06" is stored

  # TS-06 · Scenario 2: Correo ya registrado
  Scenario: Signing up with a username that already exists returns 409 and keeps the original account
    Given a user named "registro.duplicado.ts06" is already registered with password "Original!Clave2026"
    When a client signs up with username "registro.duplicado.ts06" and password "Otra!Clave2027" for company 880202
    Then the sign-up response status code should be 409
    And the sign-up error should be the conflict "USER_CONFLICT" with details containing "already exists"
    And the user named "registro.duplicado.ts06" still has the password "Original!Clave2026" and no company
