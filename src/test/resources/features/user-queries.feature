@TS-07 @IAM
Feature: User Queries
  As an authenticated developer
  I want to list the registered users and look one up by id
  So that I can see who is registered and with which company or provider

  Scenario: Listing all users returns every registered user
    Given a signed-in buyer named "consulta.sesion"
    And a queryable user named "listado.uno" linked to company 880301
    And a queryable user named "listado.dos" linked to provider 880302
    When the signed-in buyer requests the list of users
    Then the user query response status code should be 200
    And the user list should include the queryable user "listado.uno" linked to company 880301
    And the user list should include the queryable user "listado.dos" linked to provider 880302
    And the user query response should not expose any password

  Scenario: Looking up an existing user by id returns its detail
    Given a signed-in buyer named "consulta.detalle"
    And a queryable user named "detalle.uno" linked to company 880303
    When the signed-in buyer requests the queryable user "detalle.uno" by id
    Then the user query response status code should be 200
    And the user detail should show the queryable user "detalle.uno" linked to company 880303
    And the user query response should not expose any password

  Scenario: Looking up a user that does not exist returns not found with a message
    Given a signed-in buyer named "consulta.inexistente"
    When the signed-in buyer requests the user with id 999999
    Then the user query response status code should be 404
    And the user query error should be "USER_NOT_FOUND" with a message naming user 999999
