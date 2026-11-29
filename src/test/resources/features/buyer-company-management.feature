@TS-08 @BuyerCompany
Feature: Buyer Company Management
  As a platform operator
  I want to register, look up and update buyer companies
  So that the companies that request fuel stay accurate on the platform

  # Coverage map for TS-08 (CRUD de empresas compradoras):
  #   Scenario 1 (registro exitoso)     -> this file
  #   Scenario 2 (listado)              -> buyer-company-list.feature, "Listing buyer companies when companies are registered returns them"
  #   Scenario 3 (consulta por ID)      -> this file
  #   Scenario 4 (actualización)        -> this file
  #   Scenario 5 (RUC duplicado, 409)   -> pending
  # Company ids are never assumed: they come from the response or from the repository.

  # TS-08 · Scenario 1: Registro exitoso de empresa compradora
  Scenario: Registering a buyer company with complete data returns 201 and its id
    When a client registers a buyer company with:
      | name                   | ruc         | sector       | address               | contactEmail          | phone         |
      | Constructora Cusco SAC | 20880100001 | CONSTRUCTION | Av. El Sol 450, Cusco | compras@cusco.example | +51984111222 |
    Then the buyer company CRUD response status code should be 201
    And the buyer company CRUD response should show the submitted data with a generated id
    And the registered buyer company should be stored with the submitted data

  # TS-08 · Scenario 3: Consulta por ID
  Scenario: Looking up an existing buyer company by id returns its detail
    Given a stored buyer company named "Transportes Arequipa SAC" with ruc "20880100002"
    When the operator requests the stored buyer company by id
    Then the buyer company CRUD response status code should be 200
    And the buyer company CRUD response should show the stored buyer company

  # TS-08 · Scenario 4: Actualización de datos
  Scenario: Updating an existing buyer company with complete data replaces its fields
    Given a stored buyer company named "Minera Puno SAC" with ruc "20880100003"
    When the operator updates the stored buyer company with:
      | name                    | ruc         | sector | address              | contactEmail         | phone        |
      | Minera Puno Andina SAC  | 20880100004 | MINING | Jr. Lima 120, Puno   | gerencia@puno.example | +51951222333 |
    Then the buyer company CRUD response status code should be 200
    And the buyer company CRUD response should show the submitted data with the stored id
    And the stored buyer company should hold the submitted data

  # TS-08 · Scenario 4 (actual behavior): the PUT replaces the whole record, so what is not sent is cleared
  Scenario: Updating a buyer company without some fields clears them
    Given a stored buyer company named "Agro Piura SAC" with ruc "20880100005"
    When the operator updates the stored buyer company with:
      | name                     | ruc         |
      | Agro Piura Exporta SAC   | 20880100005 |
    Then the buyer company CRUD response status code should be 200
    And the buyer company CRUD response should show the submitted data with the stored id
    And the buyer company fields "sector, address, contactEmail, phone" should be empty in the response and in storage
