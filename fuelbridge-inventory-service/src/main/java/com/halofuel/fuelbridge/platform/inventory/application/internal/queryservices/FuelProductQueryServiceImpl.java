package com.halofuel.fuelbridge.platform.inventory.application.internal.queryservices;

import com.halofuel.fuelbridge.platform.inventory.application.queryservices.FuelProductQueryService;
import com.halofuel.fuelbridge.platform.inventory.domain.model.aggregates.FuelProduct;
import com.halofuel.fuelbridge.platform.inventory.domain.model.queries.GetAllFuelProductsQuery;
import com.halofuel.fuelbridge.platform.inventory.domain.model.queries.GetFuelProductByIdQuery;
import com.halofuel.fuelbridge.platform.inventory.domain.model.queries.GetFuelProductsByProviderIdQuery;
import com.halofuel.fuelbridge.platform.inventory.domain.model.queries.GetProviderInventoryQuery;
import com.halofuel.fuelbridge.platform.inventory.domain.model.queries.GetProviderInventoryProductByIdQuery;
import com.halofuel.fuelbridge.platform.inventory.domain.repositories.FuelProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class FuelProductQueryServiceImpl implements FuelProductQueryService {

    private final FuelProductRepository fuelProductRepository;

    public FuelProductQueryServiceImpl(FuelProductRepository fuelProductRepository) {
        this.fuelProductRepository = fuelProductRepository;
    }

    @Override
    public Optional<FuelProduct> handle(GetFuelProductByIdQuery query) {
        return fuelProductRepository.findActiveById(query.fuelProductId());
    }

    @Override
    public List<FuelProduct> handle(GetAllFuelProductsQuery query) {
        return fuelProductRepository.findAllActive();
    }

    @Override
    public List<FuelProduct> handle(GetFuelProductsByProviderIdQuery query) {
        return fuelProductRepository.findActiveByProviderId(query.providerId());
    }

    @Override
    public List<FuelProduct> handle(GetProviderInventoryQuery query) {
        requireProvider(query.authenticatedProviderId());
        return fuelProductRepository.findByProviderId(query.authenticatedProviderId());
    }

    @Override
    public Optional<FuelProduct> handle(GetProviderInventoryProductByIdQuery query) {
        requireProvider(query.authenticatedProviderId());
        return fuelProductRepository.findByIdAndProviderId(query.fuelProductId(), query.authenticatedProviderId());
    }

    private static void requireProvider(Long providerId) {
        if (providerId == null || providerId <= 0) {
            throw new IllegalArgumentException("An authenticated provider company is required");
        }
    }
}
