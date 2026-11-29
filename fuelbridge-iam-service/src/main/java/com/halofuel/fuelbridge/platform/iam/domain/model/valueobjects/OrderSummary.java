package com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects;

import java.time.LocalDate;

/**
 * What the company details need to know about one order, in IAM's own terms. The status is the name Ordering
 * reports, kept as text so a new Ordering status never breaks IAM.
 */
public record OrderSummary(
        Long id,
        Double requestedQuantity,
        Double totalPrice,
        String status,
        String deliveryAddress,
        LocalDate scheduledDate) {
}
