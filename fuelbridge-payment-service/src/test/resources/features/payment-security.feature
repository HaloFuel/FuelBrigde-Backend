@Payment @Security
Feature: Payment service rejects unauthenticated requests
  As the FuelBridge platform
  I want the payment service to validate the JWT issued by Identity & Access
  So that only authenticated users can read or change payment data

  Scenario: A request without a token is rejected
    When the payments are requested without a token
    Then the payment request is rejected with status 401

  Scenario: A request with a tampered token is rejected
    When the payments are requested with a tampered token
    Then the payment request is rejected with status 401

  Scenario: A request with a malformed token is rejected
    When the payments are requested with the token "not-a-jwt"
    Then the payment request is rejected with status 401

  Scenario: A request with a valid token is accepted
    When the payments are requested with a valid token
    Then the payment request is accepted with status 200
