
-- T10.10 - Migracion historica a Ordering
-- Requisitos:
-- 1. Realizar un respaldo previo de MySQL.
-- 2. Detener escrituras en las tablas involucradas.
-- 3. Verificar origen y destino en el mismo servidor MySQL.
-- 4. Ejecutar CALL solo cuando existan datos historicos.

DELIMITER $$

DROP PROCEDURE IF EXISTS fuelbridge_ordering.migrate_ordering_t1010$$

CREATE PROCEDURE fuelbridge_ordering.migrate_ordering_t1010()
BEGIN
    DECLARE v_solicitudes_origen BIGINT DEFAULT 0;
    DECLARE v_pedidos_origen BIGINT DEFAULT 0;
    DECLARE v_solicitudes_destino BIGINT DEFAULT 0;
    DECLARE v_pedidos_destino BIGINT DEFAULT 0;
    DECLARE v_outbox BIGINT DEFAULT 0;

    -- Revertir la transaccion ante cualquier error.
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    -- 1. Comprobar registros originales.
    SELECT COUNT(*) INTO v_solicitudes_origen
    FROM fuelbridge_platform.fuel_requests;

    SELECT COUNT(*) INTO v_pedidos_origen
    FROM fuelbridge_platform.fuel_orders;

    IF v_solicitudes_origen + v_pedidos_origen = 0 THEN
        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Migracion cancelada: origen sin registros';
    END IF;

    -- 2. Verificar que el destino este vacio.
    SELECT COUNT(*) INTO v_solicitudes_destino
    FROM fuelbridge_ordering.fuel_requests;

    SELECT COUNT(*) INTO v_pedidos_destino
    FROM fuelbridge_ordering.fuel_orders;

    IF v_solicitudes_destino > 0 OR v_pedidos_destino > 0 THEN
        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Migracion cancelada: destino no esta vacio';
    END IF;

    -- 3. Comprobar que el outbox este vacio.
    SELECT COUNT(*) INTO v_outbox
    FROM fuelbridge_ordering.outbox_events;

    IF v_outbox > 0 THEN
        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Migracion cancelada: outbox no esta vacio';
    END IF;

    -- 4. Migrar solicitudes conservando sus IDs.
    INSERT INTO fuelbridge_ordering.fuel_requests (
        id, created_at, updated_at,
        buyer_company_id, delivery_address, delivery_date,
        equipment_id, fuel_product_id, fuel_type,
        product_name, provider_id, quantity,
        rejection_reason, source, status, unit, unit_price
    )
    SELECT
        id, created_at, updated_at,
        buyer_company_id, delivery_address, delivery_date,
        equipment_id, fuel_product_id, fuel_type,
        product_name, provider_id, quantity,
        rejection_reason, source, status, unit, unit_price
    FROM fuelbridge_platform.fuel_requests;

    -- 5. Migrar pedidos conservando sus IDs.
    INSERT INTO fuelbridge_ordering.fuel_orders (
        id, created_at, updated_at,
        company_id, delivery_address, equipment_id,
        fuel_product_id, provider_id, request_id,
        requested_quantity, scheduled_date, status,
        total_price
    )
    SELECT
        id, created_at, updated_at,
        company_id, delivery_address, equipment_id,
        fuel_product_id, provider_id, request_id,
        requested_quantity, scheduled_date, status,
        total_price
    FROM fuelbridge_platform.fuel_orders;

    -- 6. Verificar los registros migrados.
    SELECT COUNT(*) INTO v_solicitudes_destino
    FROM fuelbridge_ordering.fuel_requests;

    SELECT COUNT(*) INTO v_pedidos_destino
    FROM fuelbridge_ordering.fuel_orders;

    IF v_solicitudes_origen <> v_solicitudes_destino
       OR v_pedidos_origen <> v_pedidos_destino THEN

        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Migracion cancelada: cantidades diferentes';
    END IF;

    -- 7. Confirmar solo si todas las validaciones pasan.
    COMMIT;

    SELECT
        'MIGRACION_OK' AS resultado,
        v_solicitudes_origen AS solicitudes_migradas,
        v_pedidos_origen AS pedidos_migrados;

END$$

DELIMITER ;

-- IMPORTANTE:
-- Este archivo solo CREA el procedimiento.
-- NO ejecuta la migracion automaticamente.
-- Para ejecutarlo tras respaldo y validaciones:
-- CALL fuelbridge_ordering.migrate_ordering_t1010();
