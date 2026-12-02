package com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects;

import java.util.List;

/**
 * The orders of a company, or the fact that they could not be read. An unavailable history is not an empty
 * one: "no orders" and "Ordering did not answer" must stay distinguishable for whoever reads the details.
 */
public record OrderHistory(List<OrderSummary> orders, boolean available) {

    public OrderHistory {
        orders = orders == null ? List.of() : List.copyOf(orders);
    }

    public static OrderHistory of(List<OrderSummary> orders) {
        return new OrderHistory(orders, true);
    }

    public static OrderHistory unavailable() {
        return new OrderHistory(List.of(), false);
    }
}
