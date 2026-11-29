package com.halofuel.fuelbridge.platform.iam.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.iam.application.commandservices.BuyerCompanyCommandService;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.exceptions.DuplicateRucException;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.BuyerCompanyRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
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
        } catch (DuplicateRucException e) {
            // Safety net: a concurrent registration took the RUC after the check above. Same 409 as the check.
            return Result.failure(rucConflict(e.getRuc()));
        } catch (Exception e) {
            // The cause goes to the server log only; the response never carries persistence details.
            log.error("Buyer company registration failed", e);
            return Result.failure(ApplicationError.unexpected("BuyerCompanyCommandService",
                    "The buyer company could not be registered"));
        }
    }

    @Override
    public Result<BuyerCompany, ApplicationError> handle(UpdateBuyerCompanyCommand command) {
        try {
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
        } catch (DuplicateRucException e) {
            // Safety net: a concurrent update took the RUC after the check above. Same 409 as the check.
            return Result.failure(rucConflict(e.getRuc()));
        } catch (Exception e) {
            // The cause goes to the server log only; the response never carries persistence details.
            log.error("Buyer company update failed", e);
            return Result.failure(ApplicationError.unexpected("BuyerCompanyCommandService",
                    "The buyer company could not be updated"));
        }
    }

    private static ApplicationError rucConflict(String ruc) {
        return ApplicationError.conflict("BuyerCompany", "RUC " + ruc + " is already registered");
    }
}
