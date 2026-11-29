package com.halofuel.fuelbridge.platform.iam.interfaces.rest.transform;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;
import com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources.BuyerCompanyDetailResource;
import com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources.OrderSummaryResource;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.OrderHistory;

import java.util.List;

public class BuyerCompanyDetailResourceAssembler {

    public static BuyerCompanyDetailResource toResource(BuyerCompany company, OrderHistory history) {
        List<OrderSummaryResource> orderSummaries = history.orders().stream()
                .map(order -> new OrderSummaryResource(
                        order.id(),
                        order.requestedQuantity(),
                        order.totalPrice(),
                        order.status(),
                        order.deliveryAddress(),
                        order.scheduledDate()
                ))
                .toList();

        return new BuyerCompanyDetailResource(
                company.getId(),
                company.getName(),
                company.getRuc(),
                company.getSector(),
                company.getAddress(),
                company.getContactEmail(),
                company.getPhone(),
                orderSummaries,
                history.available()
        );
    }
}