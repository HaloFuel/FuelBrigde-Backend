
-- T10.10 - Auditoría previa a la migración de Ordering
-- Solo lectura: no modifica ni elimina registros.

-- 1. Verificar tablas de origen y destino.
SELECT
    t.tabla,
    IF(src.table_name IS NULL, 'NO', 'SI')
        AS existe_en_platform,
    IF(dst.table_name IS NULL, 'NO', 'SI')
        AS existe_en_ordering
FROM (
    SELECT 'fuel_orders' AS tabla
    UNION ALL
    SELECT 'fuel_requests'
) t
LEFT JOIN information_schema.tables src
    ON src.table_schema = 'fuelbridge_platform'
   AND src.table_name = t.tabla
LEFT JOIN information_schema.tables dst
    ON dst.table_schema = 'fuelbridge_ordering'
   AND dst.table_name = t.tabla;

-- 2. Comparar estructuras de las tablas.
SELECT
    table_schema,
    table_name,
    column_name,
    column_type,
    is_nullable,
    column_key,
    extra
FROM information_schema.columns
WHERE table_schema IN (
    'fuelbridge_platform',
    'fuelbridge_ordering'
)
AND table_name IN (
    'fuel_orders',
    'fuel_requests'
)
ORDER BY
    table_name,
    table_schema,
    ordinal_position;

-- 3. Verificar la existencia del outbox.
SELECT
    table_schema,
    table_name
FROM information_schema.tables
WHERE table_schema = 'fuelbridge_ordering'
  AND table_name = 'outbox_events';
