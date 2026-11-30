@TS-25 @Equipment
Feature: Equipment deletion
  As a buyer company
  I want to delete equipment I no longer operate
  So that my fleet only shows equipment that can receive fuel

  Background:
    Given the buyer is authenticated
    And company 101 has registered equipment "Generador Cummins" with a 300 liter tank at 50 liters

  # TS-25 Scenario 1: Eliminación exitosa
  Scenario: Delete registered equipment
    When the buyer deletes the equipment
    Then the response status code should be 204
    And the equipment should no longer exist

  # TS-25 Scenario 2: Equipo inexistente
  Scenario: Deleting equipment that does not exist is rejected
    When the buyer deletes equipment 999999
    Then the response status code should be 404

  # TS-25 Scenario 3: Equipo con dependencias activas
  Scenario Outline: Deleting equipment with an active fuel order is rejected
    Given that equipment has a fuel order with status "<status>"
    When the buyer deletes the equipment
    Then the response status code should be 409
    And the equipment should still exist
    And Ordering should have received the buyer token

    Examples:
      | status          |
      | PENDING         |
      | CONFIRMED       |
      | DISPATCHED      |
      | PENDING_PAYMENT |

  Scenario Outline: Equipment whose fuel orders are closed can be deleted
    Given that equipment has a fuel order with status "<status>"
    When the buyer deletes the equipment
    Then the response status code should be 204
    And the equipment should no longer exist

    Examples:
      | status    |
      | PAID      |
      | CANCELLED |

  Scenario: Active orders of other equipment do not block the deletion
    Given the company has a fuel order with status "DISPATCHED" for another equipment
    When the buyer deletes the equipment
    Then the response status code should be 204
    And the equipment should no longer exist

  Scenario: Equipment is not deleted when its orders cannot be checked
    Given the Ordering service is unavailable
    When the buyer deletes the equipment
    Then the response status code should be 502
    And the equipment should still exist
