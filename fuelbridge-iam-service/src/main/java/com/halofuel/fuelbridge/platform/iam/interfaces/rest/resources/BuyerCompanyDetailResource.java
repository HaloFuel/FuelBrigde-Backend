package com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources;

import java.util.List;

public record BuyerCompanyDetailResource(
        Long id,
        String name,
        String ruc,
        String sector,
        String address,
        String contactEmail,
        String phone,
        List<OrderSummaryResource> orders,
        // false when the order source could not be read: "orders" is then empty but does not mean "no orders"
        boolean ordersAvailable
) {}