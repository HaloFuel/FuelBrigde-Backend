package com.halofuel.fuelbridge.platform.iam.application.outboundservices;

import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.OrderHistory;

/**
 * Outbound port through which Identity and Access reads the order history shown in the company details. It
 * replaces the direct use of Ordering's query service that existed inside the FuelBridge Platform.
 * Implementations never throw because the order source is down: they answer {@link OrderHistory#unavailable()}.
 */
public interface CompanyOrderHistory {

    OrderHistory findByBuyerCompany(Long companyId);

    OrderHistory findByProviderCompany(Long providerId);
}
