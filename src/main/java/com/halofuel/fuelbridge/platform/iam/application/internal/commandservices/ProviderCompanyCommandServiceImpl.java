package com.halofuel.fuelbridge.platform.iam.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.iam.application.commandservices.ProviderCompanyCommandService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.ProviderCompanyRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import org.springframework.stereotype.Service;

@Service
public class ProviderCompanyCommandServiceImpl implements ProviderCompanyCommandService {

    private final ProviderCompanyRepository providerCompanyRepository;

    public ProviderCompanyCommandServiceImpl(ProviderCompanyRepository providerCompanyRepository) {
        this.providerCompanyRepository = providerCompanyRepository;
    }

    @Override
    public Result<ProviderCompany, ApplicationError> handle(CreateProviderCompanyCommand command) {
        // RUC is unique: answer the conflict here instead of letting the database constraint surface as a 500.
        if (providerCompanyRepository.existsByRuc(command.ruc())) {
            return Result.failure(rucConflict(command.ruc()));
        }
        try {
            var providerCompany = new ProviderCompany(command);
            var saved = providerCompanyRepository.save(providerCompany);
            return Result.success(saved);
        } catch (Exception e) {
            return Result.failure(ApplicationError.unexpected("ProviderCompanyCommandService", e.getMessage()));
        }
    }

    @Override
    public Result<ProviderCompany, ApplicationError> handle(UpdateProviderCompanyCommand command) {
        var existing = providerCompanyRepository.findById(command.providerId());
        if (existing.isEmpty()) {
            return Result.failure(ApplicationError.notFound("ProviderCompany", String.valueOf(command.providerId())));
        }
        // Another company holding the RUC is a conflict; the company's own RUC is not.
        if (providerCompanyRepository.existsByRucAndIdNot(command.ruc(), command.providerId())) {
            return Result.failure(rucConflict(command.ruc()));
        }
        var company = existing.get();
        company.setName(command.name());
        company.setRuc(command.ruc());
        company.setRating(command.rating());
        company.setAddress(command.address());
        company.setPhone(command.phone());
        company.setFuelTypesOffered(command.fuelTypesOffered());
        company.setDescription(command.description());
        return Result.success(providerCompanyRepository.save(company));
    }

    private static ApplicationError rucConflict(String ruc) {
        return ApplicationError.conflict("ProviderCompany", "RUC " + ruc + " is already registered");
    }
}
