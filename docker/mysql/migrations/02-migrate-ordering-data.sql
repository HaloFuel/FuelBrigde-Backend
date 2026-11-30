
-- T10.10 - Migracion de datos historicos a Ordering
-- Ejecutar solamente despues de respaldar la BD y
-- confirmar la existencia de registros historicos.
-- Requiere que las tablas de destino esten vacias.

START TRANSACTION;

-- 1. Migrar solicitudes preservando sus IDs.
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

-- 2. Migrar pedidos preservando sus IDs.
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

-- No confirmar hasta verificar las cantidades.
-- Mantener la transaccion abierta para validacion manual.

-- 3. Comparar las cantidades.
SELECT
    (SELECT COUNT(*) FROM fuelbridge_platform.fuel_requests)
        AS solicitudes_origen,
    (SELECT COUNT(*) FROM fuelbridge_ordering.fuel_requests)
        AS solicitudes_destino,
    (SELECT COUNT(*) FROM fuelbridge_platform.fuel_orders)
        AS pedidos_origen,
    (SELECT COUNT(*) FROM fuelbridge_ordering.fuel_orders)
        AS pedidos_destino;

-- 4. Verificar que el outbox siga vacio.
SELECT COUNT(*) AS eventos_outbox
FROM fuelbridge_ordering.outbox_events;

-- IMPORTANTE:
-- Ejecutar este script en una sesion interactiva de MySQL.
-- Solo si hay datos historicos y las cantidades coinciden,
-- ejecutar manualmente COMMIT en la misma sesion.
-- Si las cantidades no coinciden, ejecutar ROLLBACK.
