@TS-09 @ProviderCompany
Feature: Provider Company Management
  As a platform operator
  I want to register, list, look up and update provider companies
  So that the fuel suppliers stay accurate on the platform

  # Coverage map for TS-09 (CRUD de empresas proveedoras):
  #   Scenario 1 (registro exitoso)     -> this file
  #   Scenario 2 (listado)              -> this file
  #   Scenario 3 (consulta por ID)      -> this file
  #   Scenario 4 (actualización)        -> this file
  #   Scenario 5 (RUC duplicado, 409)   -> this file (registering and updating)
  # provider-company-detail.feature covers the order-history detail (/details), not these scenarios.
  # Company ids are never assumed: they come from the response or from the repository.

  # TS-09 · Scenario 1: Registro exitoso de empresa proveedora
  Scenario: Registering a provider company with complete data returns 201 and its id
    When a client registers a provider company with:
      | name                  | ruc         | rating | address                | phone        | fuelTypesOffered      | description                 |
      | Petroandina Sur SAC   | 20880200001 | 4.6    | Av. Costanera 900, Ilo | +51953444555 | DIESEL,GASOLINE_95    | Suministro para minería sur |
    Then the provider company CRUD response status code should be 201
    And the provider company CRUD response should show the submitted data with a generated id
    And the registered provider company should be stored with the submitted data

  # TS-09 · Scenario 2: Listado de empresas proveedoras
  Scenario: Listing provider companies returns the registered ones
    Given a stored provider company named "Distribuidora Tacna SAC" with ruc "20880200002"
    And a stored provider company named "Combustibles Ica SAC" with ruc "20880200003"
    When the operator requests the list of provider companies
    Then the provider company CRUD response status code should be 200
    And the provider company list should contain the stored provider company "Distribuidora Tacna SAC"
    And the provider company list should contain the stored provider company "Combustibles Ica SAC"

  # TS-09 · Scenario 3: Consulta por ID
  Scenario: Looking up an existing provider company by id returns its detail
    Given a stored provider company named "Energía Huánuco SAC" with ruc "20880200004"
    When the operator requests the stored provider company by id
    Then the provider company CRUD response status code should be 200
    And the provider company CRUD response should show the stored provider company

  # TS-09 · Scenario 4: Actualización de datos
  Scenario: Updating an existing provider company with complete data replaces its fields
    Given a stored provider company named "Gasoholes Tumbes SAC" with ruc "20880200005"
    When the operator updates the stored provider company with:
      | name                     | ruc         | rating | address             | phone        | fuelTypesOffered | description            |
      | Gasoholes Tumbes Norte   | 20880200006 | 4.9    | Av. Grau 77, Tumbes | +51954666777 | DIESEL           | Cobertura norte actualizada |
    Then the provider company CRUD response status code should be 200
    And the provider company CRUD response should show the submitted data with the stored id
    And the stored provider company should hold the submitted data

  # TS-09 · Scenario 4 (actual behavior): the PUT replaces the whole record, so what is not sent is cleared
  Scenario: Updating a provider company without some fields clears them
    Given a stored provider company named "Lubricantes Junín SAC" with ruc "20880200007"
    When the operator updates the stored provider company with:
      | name                       | ruc         |
      | Lubricantes Junín Centro   | 20880200007 |
    Then the provider company CRUD response status code should be 200
    And the provider company CRUD response should show the submitted data with the stored id
    And the provider company fields "rating, address, phone, description" should be empty in the response and in storage
    And the provider company should offer no fuel types in the response and in storage

  # TS-09 · Scenario 5: RUC duplicado al registrar
  Scenario: Registering a provider company with an already registered RUC returns 409
    Given a stored provider company named "Petrosur Moquegua SAC" with ruc "20880200008"
    When a client registers a provider company with:
      | name                     | ruc         | fuelTypesOffered |
      | Petrosur Moquegua Norte  | 20880200008 | DIESEL           |
    Then the provider company CRUD response status code should be 409
    And the provider company CRUD error should be a conflict mentioning ruc "20880200008"
    And the provider company CRUD error should not expose database details
    And only one provider company should be stored with ruc "20880200008"

  # TS-09 · Scenario 5 (actualización): the RUC of another company cannot be taken
  Scenario: Updating a provider company with the RUC of another company returns 409 and changes nothing
    Given a stored provider company named "Combustibles Cajamarca SAC" with ruc "20880200009"
    And another stored provider company named "Combustibles Ancash SAC" with ruc "20880200010"
    When the operator updates the stored provider company with:
      | name                            | ruc         |
      | Combustibles Cajamarca Renombra | 20880200010 |
    Then the provider company CRUD response status code should be 409
    And the provider company CRUD error should be a conflict mentioning ruc "20880200010"
    And the provider company CRUD error should not expose database details
    And the stored provider company should keep its name "Combustibles Cajamarca SAC" and ruc "20880200009"

  # TS-09 · Scenario 4: keeping its own RUC while updating is not a conflict
  Scenario: Updating a provider company while keeping its own RUC succeeds
    Given a stored provider company named "Energía Ayacucho SAC" with ruc "20880200011"
    And another stored provider company named "Energía Pasco SAC" with ruc "20880200012"
    When the operator updates the stored provider company with:
      | name                    | ruc         | rating | address              | phone        | fuelTypesOffered | description         |
      | Energía Ayacucho Sierra | 20880200011 | 4.2    | Av. Mariscal 15      | +51966333444 | DIESEL,GLP       | Cobertura sierra    |
    Then the provider company CRUD response status code should be 200
    And the provider company CRUD response should show the submitted data with the stored id
    And the stored provider company should hold the submitted data

  # RUC normalization: surrounding spaces are not part of the RUC (TS-09 · Scenario 5 and Scenario 4)
  Scenario: Registering a provider company whose RUC only differs by surrounding spaces returns 409
    When a client registers a provider company named "Petrolera Huaraz SAC" with ruc "20880000101"
    Then the provider company CRUD response status code should be 201
    When a client registers a provider company named "Petrolera Huaraz Duplicada SAC" with ruc " 20880000101 "
    Then the provider company CRUD response status code should be 409
    And the provider company CRUD error should be a conflict mentioning ruc "20880000101"
    And the provider company CRUD error should not expose database details
    And only one provider company should be stored with ruc "20880000101"
    And no provider company should be stored with a ruc containing surrounding spaces

  Scenario: Updating a provider company with the space-padded RUC of another company returns 409 and changes nothing
    Given a stored provider company named "Combustibles Tarma SAC" with ruc "20880000102"
    And another stored provider company named "Combustibles Jauja SAC" with ruc "20880000103"
    When the operator updates the stored provider company changing its ruc to " 20880000103 "
    Then the provider company CRUD response status code should be 409
    And the provider company CRUD error should be a conflict mentioning ruc "20880000103"
    And the provider company CRUD error should not expose database details
    And the stored provider company should keep all its original data
    And no provider company should be stored with a ruc containing surrounding spaces

  Scenario: Registering a provider company with a space-padded RUC stores it without the spaces
    When a client registers a provider company named "Distribuidora Tarma SAC" with ruc "  20880000104  "
    Then the provider company CRUD response status code should be 201
    And the provider company CRUD response should show ruc "20880000104"
    And the registered provider company should be stored with ruc "20880000104"

  Scenario: Updating a provider company with its own space-padded RUC is not a conflict
    Given a stored provider company named "Energía Satipo SAC" with ruc "20880000105"
    And another stored provider company named "Energía Chanchamayo SAC" with ruc "20880000106"
    When the operator updates the stored provider company changing its ruc to " 20880000105 "
    Then the provider company CRUD response status code should be 200
    And the provider company CRUD response should show ruc "20880000105"
    And the stored provider company should keep its name "Energía Satipo SAC" and ruc "20880000105"
