@TS-17 @Fulfillment
Feature: Delivery failure and tracking
  As a fuel provider
  I want to register a delivery that could not be made and look up my deliveries
  So that every delivery keeps an accurate status and can be tracked by id, provider and order

  Background:
    Given provider 202 has a dispatched delivery for order 7001
    And provider 202 has a scheduled delivery for order 7002
    And provider 303 has a scheduled delivery for order 7003

  # TS-17 Scenario 4: Marcar entrega como fallida
  Scenario: A delivery that could not be made is marked as failed with its reason
    When the provider reports that the delivery for order 7001 failed because "El acceso a la obra permanece cerrado."
    Then the tracking response status code should be 200
    And the returned delivery status should be "FAILED"
    And the returned delivery notes should be "El acceso a la obra permanece cerrado."
    And the stored delivery for order 7001 should be "FAILED" with the reason "El acceso a la obra permanece cerrado."

  Scenario: Reporting the failure of an unknown delivery returns not found
    When the provider reports that delivery 999999 failed because "Sin acceso a la obra."
    Then the tracking response status code should be 404

  # TS-17 Scenario 5: Consulta de entregas (todas, por ID, por proveedor, por pedido)
  Scenario: List all deliveries
    When all deliveries are requested
    Then the tracking response status code should be 200
    And the returned deliveries should be for orders "7001, 7002, 7003"

  Scenario: Get a delivery by its id
    When the delivery for order 7002 is requested by its id
    Then the tracking response status code should be 200
    And the returned delivery should be for order 7002
    And the returned delivery status should be "SCHEDULED"

  Scenario: List the deliveries of a provider
    When the deliveries of provider 202 are requested
    Then the tracking response status code should be 200
    And the returned deliveries should be for orders "7001, 7002"

  Scenario: Get the delivery of an order
    When the delivery of order 7003 is requested
    Then the tracking response status code should be 200
    And the returned delivery should be for order 7003
    And the returned delivery should belong to provider 303

  Scenario: Requesting an unknown delivery returns not found
    When delivery 999999 is requested by its id
    Then the tracking response status code should be 404
