package com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources;

import java.util.List;

public record ProviderCompanyDetailResource(
        Long id,
        String name,
        String ruc,
        Double rating,
        String address,
        String phone,
        List<String> fuelTypesOffered,
        String description,
        List<OrderSummaryResource> orders,
        // false when the order source could not be read: "orders" is then empty but does not mean "no orders"
        boolean ordersAvailable
) {}