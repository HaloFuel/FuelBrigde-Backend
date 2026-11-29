package com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.adapters;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.exceptions.DuplicateRucException;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.BuyerCompanyRepository;
import com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.assemblers.BuyerCompanyPersistenceAssembler;
import com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.repositories.BuyerCompanyPersistenceRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class BuyerCompanyRepositoryImpl implements BuyerCompanyRepository {

    private final BuyerCompanyPersistenceRepository buyerCompanyRepository;

    public BuyerCompanyRepositoryImpl(BuyerCompanyPersistenceRepository buyerCompanyRepository) {
        this.buyerCompanyRepository = buyerCompanyRepository;
    }

    @Override
    public Optional<BuyerCompany> findById(Long id) {
        return buyerCompanyRepository.findById(id)
                .map(BuyerCompanyPersistenceAssembler::toDomainFromPersistence);
    }

    @Override
    public List<BuyerCompany> findAll() {
        return buyerCompanyRepository.findAll().stream()
                .map(BuyerCompanyPersistenceAssembler::toDomainFromPersistence)
                .toList();
    }

    @Override
    public BuyerCompany save(BuyerCompany buyerCompany) {
        var entity = BuyerCompanyPersistenceAssembler.toPersistenceFromDomain(buyerCompany);
        try {
            return BuyerCompanyPersistenceAssembler.toDomainFromPersistence(buyerCompanyRepository.save(entity));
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
        return ownId == null ? buyerCompanyRepository.existsByRuc(ruc) : buyerCompanyRepository.existsByRucAndIdNot(ruc, ownId);
    }

    @Override
    public boolean existsByRuc(String ruc) {
        return buyerCompanyRepository.existsByRuc(ruc);
    }

    @Override
    public boolean existsByRucAndIdNot(String ruc, Long id) {
        return buyerCompanyRepository.existsByRucAndIdNot(ruc, id);
    }
}
