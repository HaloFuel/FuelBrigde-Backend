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
        // RUC is unique: answer the conflict here instead of letting the database constraint surface as a 500.
        if (buyerCompanyRepository.existsByRuc(command.ruc())) {
            return Result.failure(rucConflict(command.ruc()));
        }
        try {
            var buyerCompany = new BuyerCompany(command);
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
        // Another company holding the RUC is a conflict; the company's own RUC is not.
        if (buyerCompanyRepository.existsByRucAndIdNot(command.ruc(), command.companyId())) {
            return Result.failure(rucConflict(command.ruc()));
        }
        var company = existing.get();
        company.setName(command.name());
        company.setRuc(command.ruc());
        company.setSector(command.sector());
        company.setAddress(command.address());
        company.setContactEmail(command.contactEmail());
        company.setPhone(command.phone());
        return Result.success(buyerCompanyRepository.save(company));
    }

    private static ApplicationError rucConflict(String ruc) {
        return ApplicationError.conflict("BuyerCompany", "RUC " + ruc + " is already registered");
    }
}
