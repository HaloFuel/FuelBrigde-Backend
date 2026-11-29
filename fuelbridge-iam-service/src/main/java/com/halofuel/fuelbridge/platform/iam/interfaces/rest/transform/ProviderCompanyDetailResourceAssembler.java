package com.halofuel.fuelbridge.platform.iam.interfaces.rest.transform;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;
import com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources.OrderSummaryResource;
import com.halofuel.fuelbridge.platform.iam.interfaces.rest.resources.ProviderCompanyDetailResource;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.OrderHistory;

import java.util.List;

public class ProviderCompanyDetailResourceAssembler {

    public static ProviderCompanyDetailResource toResource(ProviderCompany company, OrderHistory history) {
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

        return new ProviderCompanyDetailResource(
                company.getId(),
                company.getName(),
                company.getRuc(),
                company.getRating(),
                company.getAddress(),
                company.getPhone(),
                company.getFuelTypesOffered(),
                company.getDescription(),
                orderSummaries,
                history.available()
        );
    }
}