@TS-06 @IAM
Feature: User Sign-Up
  As a prospective user
  I want to register an account
  So that I can sign in and use the platform

  # Coverage map for TS-06 (Registro de usuario):
  #   Scenario 1 (registro exitoso, 201)  -> "Signing up with an ordinary username succeeds"
  #   Scenario 2 (correo ya registrado)   -> "Signing up with a username that already exists returns 409 and keeps the original account"
  #   Scenario 3 (datos inválidos, 400)   -> "Signing up with invalid data returns 400..." and "...an empty body..."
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
    When a client signs up with username "registro.normal.ts06@empresa.example" and password "Normal!Clave2026" for company 880201
    Then the sign-up response status code should be 201
    And the sign-up response should show the username "registro.normal.ts06@empresa.example" and company 880201
    And a user named "registro.normal.ts06@empresa.example" is stored

  # TS-06 · Scenario 2: Correo ya registrado
  Scenario: Signing up with a username that already exists returns 409 and keeps the original account
    Given a user named "registro.duplicado.ts06@empresa.example" is already registered with password "Original!Clave2026"
    When a client signs up with username "registro.duplicado.ts06@empresa.example" and password "Otra!Clave2027" for company 880202
    Then the sign-up response status code should be 409
    And the sign-up error should be the conflict "USER_CONFLICT" with details containing "already exists"
    And the user named "registro.duplicado.ts06@empresa.example" still has the password "Original!Clave2026" and no company

  # TS-06 · Scenario 3: Datos inválidos o incompletos
  # The rules are the ones the sign-up Swagger promises: the username is a valid email and the password is not
  # empty. Every invalid field is named in the response.
  Scenario Outline: Signing up with invalid data returns 400 naming the invalid field
    When a client signs up with username "<username>" and password "<password>"
    Then the sign-up response status code should be 400
    And the sign-up error should be on field "<field>" with message containing "<reason>"
    And no user named "<username>" is stored

    Examples:
      | username                 | password         | field    | reason               |
      |                          | Valida!Clave2026 | username | is required          |
      | no-es-un-correo          | Valida!Clave2026 | username | valid email address  |
      | usuario@sin-punto        | Valida!Clave2026 | username | valid email address  |
      | con espacio@empresa.pe   | Valida!Clave2026 | username | valid email address  |
      | sin.clave.ts06@empresa.pe |                  | password | is required          |

  Scenario: Signing up with an empty body returns 400 naming every missing field
    When a client signs up with an empty body
    Then the sign-up response status code should be 400
    And the sign-up error should be on field "username" with message containing "username is required"
    And the sign-up error should be on field "password" with message containing "password is required"

  # TS-06 · Scenario 3 (roles): an unknown role is invalid data. The answer names the roles that exist and says
  # nothing of how they are implemented (no enum or class name, no exception text).
  Scenario Outline: Signing up with an unknown role returns 400 without revealing how roles are implemented
    When a client signs up with username "<username>", password "Valida!Clave2026" and role "<role>"
    Then the sign-up response status code should be 400
    And the sign-up error should be on field "roles" with message containing "ROLE_BUYER, ROLE_PROVIDER"
    And the sign-up response should not reveal how roles are implemented
    And no user named "<username>" is stored

    Examples:
      | username                       | role       |
      | rol.inexistente.ts06@empresa.pe | ROLE_NOPE  |
      | rol.minuscula.ts06@empresa.pe   | role_buyer |
      | rol.vacio.ts06@empresa.pe       |            |
