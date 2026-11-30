package com.halofuel.fuelbridge.platform.iam.domain.repositories;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;

import java.util.List;
import java.util.Optional;

public interface BuyerCompanyRepository {
    Optional<BuyerCompany> findById(Long id);
    List<BuyerCompany> findAll();
    /**
     * @throws com.halofuel.fuelbridge.platform.iam.domain.model.exceptions.DuplicateRucException when another
     *         company already holds the RUC (the uniqueness check lost a race with a concurrent save)
     */
    BuyerCompany save(BuyerCompany buyerCompany);
    boolean existsByRuc(String ruc);
    /** True when a company other than the given one already holds the RUC, so keeping its own RUC is no conflict. */
    boolean existsByRucAndIdNot(String ruc, Long id);
}
