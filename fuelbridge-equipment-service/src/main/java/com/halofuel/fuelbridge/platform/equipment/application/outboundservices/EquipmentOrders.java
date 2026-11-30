package com.halofuel.fuelbridge.platform.equipment.application.outboundservices;

/**
 * Outbound port that tells Equipment whether a piece of equipment is still referenced
 * by an active fuel order. Fuel orders belong to Ordering, so Equipment asks for them
 * instead of reading another bounded context's data (TS-25, Scenario 3).
 */
public interface EquipmentOrders {

    /**
     * @param companyId   buyer company that owns the equipment
     * @param equipmentId equipment that is about to be deleted
     * @return {@code true} when an order of that company for that equipment is not yet closed
     */
    boolean hasActiveOrders(Long companyId, Long equipmentId);
}
