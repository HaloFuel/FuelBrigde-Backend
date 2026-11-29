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
  #   Scenario 5 (RUC duplicado, 409)   -> this file (registering and updating)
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

  # TS-08 · Scenario 5: RUC duplicado al registrar
  Scenario: Registering a buyer company with an already registered RUC returns 409
    Given a stored buyer company named "Logística Tacna SAC" with ruc "20880100006"
    When a client registers a buyer company with:
      | name                    | ruc         | sector    |
      | Logística Tacna Norte   | 20880100006 | LOGISTICS |
    Then the buyer company CRUD response status code should be 409
    And the buyer company CRUD error should be a conflict mentioning ruc "20880100006"
    And the buyer company CRUD error should not expose database details
    And only one buyer company should be stored with ruc "20880100006"

  # TS-08 · Scenario 5 (actualización): the RUC of another company cannot be taken
  Scenario: Updating a buyer company with the RUC of another company returns 409 and changes nothing
    Given a stored buyer company named "Transportes Ica SAC" with ruc "20880100007"
    And another stored buyer company named "Transportes Piura SAC" with ruc "20880100008"
    When the operator updates the stored buyer company with:
      | name                       | ruc         |
      | Transportes Ica Renombrada | 20880100008 |
    Then the buyer company CRUD response status code should be 409
    And the buyer company CRUD error should be a conflict mentioning ruc "20880100008"
    And the buyer company CRUD error should not expose database details
    And the stored buyer company should keep its name "Transportes Ica SAC" and ruc "20880100007"

  # TS-08 · Scenario 4: keeping its own RUC while updating is not a conflict
  Scenario: Updating a buyer company while keeping its own RUC succeeds
    Given a stored buyer company named "Servicios Tarapoto SAC" with ruc "20880100009"
    And another stored buyer company named "Servicios Iquitos SAC" with ruc "20880100010"
    When the operator updates the stored buyer company with:
      | name                      | ruc         | sector      | address            | contactEmail            | phone        |
      | Servicios Tarapoto Selva  | 20880100009 | AGRICULTURE | Jr. Ayacucho 33    | gerencia@tarapoto.example | +51942888999 |
    Then the buyer company CRUD response status code should be 200
    And the buyer company CRUD response should show the submitted data with the stored id
    And the stored buyer company should hold the submitted data

  # RUC normalization: surrounding spaces are not part of the RUC (TS-08 · Scenario 5 and Scenario 4)
  Scenario: Registering a buyer company whose RUC only differs by surrounding spaces returns 409
    When a client registers a buyer company named "Agro Huaraz SAC" with ruc "20880000001"
    Then the buyer company CRUD response status code should be 201
    When a client registers a buyer company named "Agro Huaraz Duplicada SAC" with ruc " 20880000001 "
    Then the buyer company CRUD response status code should be 409
    And the buyer company CRUD error should be a conflict mentioning ruc "20880000001"
    And the buyer company CRUD error should not expose database details
    And only one buyer company should be stored with ruc "20880000001"
    And no buyer company should be stored with a ruc containing surrounding spaces

  Scenario: Updating a buyer company with the space-padded RUC of another company returns 409 and changes nothing
    Given a stored buyer company named "Transportes Tarma SAC" with ruc "20880000002"
    And another stored buyer company named "Transportes Jauja SAC" with ruc "20880000003"
    When the operator updates the stored buyer company changing its ruc to " 20880000003 "
    Then the buyer company CRUD response status code should be 409
    And the buyer company CRUD error should be a conflict mentioning ruc "20880000003"
    And the buyer company CRUD error should not expose database details
    And the stored buyer company should keep all its original data
    And no buyer company should be stored with a ruc containing surrounding spaces

  Scenario: Registering a buyer company with a space-padded RUC stores it without the spaces
    When a client registers a buyer company named "Minera Tarma SAC" with ruc "  20880000004  "
    Then the buyer company CRUD response status code should be 201
    And the buyer company CRUD response should show ruc "20880000004"
    And the registered buyer company should be stored with ruc "20880000004"

  Scenario: Updating a buyer company with its own space-padded RUC is not a conflict
    Given a stored buyer company named "Servicios Satipo SAC" with ruc "20880000005"
    And another stored buyer company named "Servicios Chanchamayo SAC" with ruc "20880000006"
    When the operator updates the stored buyer company changing its ruc to " 20880000005 "
    Then the buyer company CRUD response status code should be 200
    And the buyer company CRUD response should show ruc "20880000005"
    And the stored buyer company should keep its name "Servicios Satipo SAC" and ruc "20880000005"
