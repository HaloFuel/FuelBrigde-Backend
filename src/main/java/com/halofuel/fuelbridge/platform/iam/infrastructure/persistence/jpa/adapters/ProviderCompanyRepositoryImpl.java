package com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.adapters;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.exceptions.DuplicateRucException;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.ProviderCompanyRepository;
import com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.assemblers.ProviderCompanyPersistenceAssembler;
import com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.repositories.ProviderCompanyPersistenceRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ProviderCompanyRepositoryImpl implements ProviderCompanyRepository {

    private final ProviderCompanyPersistenceRepository providerCompanyRepository;

    public ProviderCompanyRepositoryImpl(ProviderCompanyPersistenceRepository providerCompanyRepository) {
        this.providerCompanyRepository = providerCompanyRepository;
    }

    @Override
    public Optional<ProviderCompany> findById(Long id) {
        return providerCompanyRepository.findById(id)
                .map(ProviderCompanyPersistenceAssembler::toDomainFromPersistence);
    }

    @Override
    public List<ProviderCompany> findAll() {
        return providerCompanyRepository.findAll().stream()
                .map(ProviderCompanyPersistenceAssembler::toDomainFromPersistence)
                .toList();
    }

    @Override
    public ProviderCompany save(ProviderCompany providerCompany) {
        var entity = ProviderCompanyPersistenceAssembler.toPersistenceFromDomain(providerCompany);
        try {
            return ProviderCompanyPersistenceAssembler.toDomainFromPersistence(providerCompanyRepository.save(entity));
        } catch (DataIntegrityViolationException e) {
            // A unique and a NOT NULL violation raise this same exception, so ask the database whether another
            // company now holds the RUC: only then is this the lost race. The failed transaction is already
            // rolled back, so this check runs on its own. Anything else is rethrown untouched.
            if (isRucHeldByAnotherCompany(entity.getRuc(), entity.getId())) {
                throw new DuplicateRucException(entity.getRuc(), e);
            }
            throw e;
        }
    }

    private boolean isRucHeldByAnotherCompany(String ruc, Long ownId) {
        if (ruc == null) {
            return false;
        }
        return ownId == null ? providerCompanyRepository.existsByRuc(ruc) : providerCompanyRepository.existsByRucAndIdNot(ruc, ownId);
    }

    @Override
    public boolean existsByRuc(String ruc) {
        return providerCompanyRepository.existsByRuc(ruc);
    }

    @Override
    public boolean existsByRucAndIdNot(String ruc, Long id) {
        return providerCompanyRepository.existsByRucAndIdNot(ruc, id);
    }
}
