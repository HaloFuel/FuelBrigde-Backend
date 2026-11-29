package com.halofuel.fuelbridge.platform.iam.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.iam.application.commandservices.ProviderCompanyCommandService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.exceptions.DuplicateRucException;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.ProviderCompanyRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ProviderCompanyCommandServiceImpl implements ProviderCompanyCommandService {

    private final ProviderCompanyRepository providerCompanyRepository;

    public ProviderCompanyCommandServiceImpl(ProviderCompanyRepository providerCompanyRepository) {
        this.providerCompanyRepository = providerCompanyRepository;
    }

    @Override
    public Result<ProviderCompany, ApplicationError> handle(CreateProviderCompanyCommand command) {
        try {
            // The aggregate normalises the RUC; every check below uses its value, never the raw input.
            var providerCompany = new ProviderCompany(command);
            // RUC is unique: answer the conflict here instead of letting the database constraint surface as a 500.
            if (providerCompanyRepository.existsByRuc(providerCompany.getRuc())) {
                return Result.failure(rucConflict(providerCompany.getRuc()));
            }
            var saved = providerCompanyRepository.save(providerCompany);
            return Result.success(saved);
        } catch (DuplicateRucException e) {
            // Safety net: a concurrent registration took the RUC after the check above. Same 409 as the check.
            return Result.failure(rucConflict(e.getRuc()));
        } catch (Exception e) {
            // The cause goes to the server log only; the response never carries persistence details.
            log.error("Provider company registration failed", e);
            return Result.failure(ApplicationError.unexpected("ProviderCompanyCommandService",
                    "The provider company could not be registered"));
        }
    }

    @Override
    public Result<ProviderCompany, ApplicationError> handle(UpdateProviderCompanyCommand command) {
        try {
            var existing = providerCompanyRepository.findById(command.providerId());
            if (existing.isEmpty()) {
                return Result.failure(ApplicationError.notFound("ProviderCompany", String.valueOf(command.providerId())));
            }
            var company = existing.get();
            // In memory only: nothing is persisted unless the checks below pass. The aggregate normalises the RUC.
            company.replaceWith(command);
            // Another company holding the RUC is a conflict; the company's own RUC is not.
            if (providerCompanyRepository.existsByRucAndIdNot(company.getRuc(), company.getId())) {
                return Result.failure(rucConflict(company.getRuc()));
            }
            return Result.success(providerCompanyRepository.save(company));
        } catch (DuplicateRucException e) {
            // Safety net: a concurrent update took the RUC after the check above. Same 409 as the check.
            return Result.failure(rucConflict(e.getRuc()));
        } catch (Exception e) {
            // The cause goes to the server log only; the response never carries persistence details.
            log.error("Provider company update failed", e);
            return Result.failure(ApplicationError.unexpected("ProviderCompanyCommandService",
                    "The provider company could not be updated"));
        }
    }

    private static ApplicationError rucConflict(String ruc) {
        return ApplicationError.conflict("ProviderCompany", "RUC " + ruc + " is already registered");
    }
}
