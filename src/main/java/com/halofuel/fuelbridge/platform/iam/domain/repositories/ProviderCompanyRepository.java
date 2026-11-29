package com.halofuel.fuelbridge.platform.iam.domain.repositories;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;

import java.util.List;
import java.util.Optional;

public interface ProviderCompanyRepository {
    Optional<ProviderCompany> findById(Long id);
    List<ProviderCompany> findAll();
    ProviderCompany save(ProviderCompany providerCompany);
    boolean existsByRuc(String ruc);
    /** True when a company other than the given one already holds the RUC, so keeping its own RUC is no conflict. */
    boolean existsByRucAndIdNot(String ruc, Long id);
}
