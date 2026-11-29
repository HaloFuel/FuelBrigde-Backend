package com.halofuel.fuelbridge.platform.iam.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.iam.application.commandservices.BuyerCompanyCommandService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.BuyerCompanyRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import org.springframework.stereotype.Service;

@Service
public class BuyerCompanyCommandServiceImpl implements BuyerCompanyCommandService {

    private final BuyerCompanyRepository buyerCompanyRepository;

    public BuyerCompanyCommandServiceImpl(BuyerCompanyRepository buyerCompanyRepository) {
        this.buyerCompanyRepository = buyerCompanyRepository;
    }

    @Override
    public Result<BuyerCompany, ApplicationError> handle(CreateBuyerCompanyCommand command) {
        try {
            // The aggregate normalises the RUC; every check below uses its value, never the raw input.
            var buyerCompany = new BuyerCompany(command);
            // RUC is unique: answer the conflict here instead of letting the database constraint surface as a 500.
            if (buyerCompanyRepository.existsByRuc(buyerCompany.getRuc())) {
                return Result.failure(rucConflict(buyerCompany.getRuc()));
            }
            var saved = buyerCompanyRepository.save(buyerCompany);
            return Result.success(saved);
        } catch (Exception e) {
            return Result.failure(ApplicationError.unexpected("BuyerCompanyCommandService", e.getMessage()));
        }
    }

    @Override
    public Result<BuyerCompany, ApplicationError> handle(UpdateBuyerCompanyCommand command) {
        var existing = buyerCompanyRepository.findById(command.companyId());
        if (existing.isEmpty()) {
            return Result.failure(ApplicationError.notFound("BuyerCompany", String.valueOf(command.companyId())));
        }
        var company = existing.get();
        // In memory only: nothing is persisted unless the checks below pass. The aggregate normalises the RUC.
        company.replaceWith(command);
        // Another company holding the RUC is a conflict; the company's own RUC is not.
        if (buyerCompanyRepository.existsByRucAndIdNot(company.getRuc(), company.getId())) {
            return Result.failure(rucConflict(company.getRuc()));
        }
        return Result.success(buyerCompanyRepository.save(company));
    }

    private static ApplicationError rucConflict(String ruc) {
        return ApplicationError.conflict("BuyerCompany", "RUC " + ruc + " is already registered");
    }
}
