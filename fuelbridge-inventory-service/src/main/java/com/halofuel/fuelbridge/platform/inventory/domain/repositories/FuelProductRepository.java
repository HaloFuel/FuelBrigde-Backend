package com.halofuel.fuelbridge.platform.inventory.domain.repositories;

import com.halofuel.fuelbridge.platform.inventory.domain.model.aggregates.FuelProduct;

import java.util.List;
import java.util.Optional;

public interface FuelProductRepository {
    Optional<FuelProduct> findById(Long id);
    Optional<FuelProduct> findActiveById(Long id);
    Optional<FuelProduct> findByIdAndProviderId(Long id, Long providerId);
    List<FuelProduct> findAllActive();
    List<FuelProduct> findActiveByProviderId(Long providerId);
    List<FuelProduct> findAll();
    List<FuelProduct> findByProviderId(Long providerId);
    FuelProduct save(FuelProduct fuelProduct);
    boolean existsById(Long id);
    void deleteById(Long id);
}
