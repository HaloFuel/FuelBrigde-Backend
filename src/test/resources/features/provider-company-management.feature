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
  #   Scenario 5 (RUC duplicado, 409)   -> pending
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
