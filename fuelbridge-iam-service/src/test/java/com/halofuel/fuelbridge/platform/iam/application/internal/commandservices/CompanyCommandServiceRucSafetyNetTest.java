package com.halofuel.fuelbridge.platform.iam.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.exceptions.DuplicateRucException;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.BuyerCompanyRepository;
import com.halofuel.fuelbridge.platform.iam.domain.repositories.ProviderCompanyRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @summary Pruebas unitarias de la red de seguridad de unicidad de RUC en los command services de empresas.
 * @remarks Con repositorios simulados cuyo guardado falla, verifica que la pérdida de una carrera (la
 * comprobación previa dijo "libre" pero el guardado chocó) produce exactamente el mismo error de conflicto que
 * la comprobación previa, y que cualquier otro fallo del guardado se responde con un mensaje genérico sin
 * arrastrar el texto de la excepción.
 * @author HaloFuel
 */
class CompanyCommandServiceRucSafetyNetTest {

    private static final String RUC = "20880000601";

    private BuyerCompanyRepository buyers;
    private BuyerCompanyCommandServiceImpl buyerService;
    private ProviderCompanyRepository providers;
    private ProviderCompanyCommandServiceImpl providerService;

    @BeforeEach
    void setUp() {
        buyers = mock(BuyerCompanyRepository.class);
        buyerService = new BuyerCompanyCommandServiceImpl(buyers);
        providers = mock(ProviderCompanyRepository.class);
        providerService = new ProviderCompanyCommandServiceImpl(providers);
    }

    private static CreateBuyerCompanyCommand createBuyer() {
        return new CreateBuyerCompanyCommand("Nueva SAC", RUC, null, null, null, null);
    }

    private static ApplicationError errorOf(Result<?, ApplicationError> result) {
        assertThat(result.isFailure()).isTrue();
        return ((Result.Failure<?, ApplicationError>) result).error();
    }

    @Test
    void buyerCreateLosingTheRaceReturnsTheSameConflictAsTheCheck() {
        when(buyers.existsByRuc(RUC)).thenReturn(true);
        var byCheck = errorOf(buyerService.handle(createBuyer()));

        when(buyers.existsByRuc(RUC)).thenReturn(false);
        when(buyers.save(any(BuyerCompany.class))).thenThrow(new DuplicateRucException(RUC, new RuntimeException("insert into buyer_companies")));
        var byConstraint = errorOf(buyerService.handle(createBuyer()));

        assertThat(byConstraint).isEqualTo(byCheck);
        assertThat(byConstraint.code()).isEqualTo("BUYERCOMPANY_CONFLICT");
        assertThat(byConstraint.details()).isEqualTo("RUC " + RUC + " is already registered");
    }

    @Test
    void providerCreateLosingTheRaceReturnsTheSameConflictAsTheCheck() {
        var command = new CreateProviderCompanyCommand("Nueva SAC", RUC, null, null, null, List.of(), null);
        when(providers.existsByRuc(RUC)).thenReturn(true);
        var byCheck = errorOf(providerService.handle(command));

        when(providers.existsByRuc(RUC)).thenReturn(false);
        when(providers.save(any(ProviderCompany.class))).thenThrow(new DuplicateRucException(RUC, null));
        var byConstraint = errorOf(providerService.handle(command));

        assertThat(byConstraint).isEqualTo(byCheck);
        assertThat(byConstraint.code()).isEqualTo("PROVIDERCOMPANY_CONFLICT");
    }

    @Test
    void buyerUpdateLosingTheRaceReturnsTheConflict() {
        var existing = new BuyerCompany(new CreateBuyerCompanyCommand("Vieja SAC", "20880000602", null, null, null, null));
        existing.setId(9L);
        when(buyers.findById(9L)).thenReturn(Optional.of(existing));
        when(buyers.existsByRucAndIdNot(RUC, 9L)).thenReturn(false);
        when(buyers.save(any(BuyerCompany.class))).thenThrow(new DuplicateRucException(RUC, null));

        var error = errorOf(buyerService.handle(new UpdateBuyerCompanyCommand(9L, "Vieja SAC", RUC, null, null, null, null)));

        assertThat(error.code()).isEqualTo("BUYERCOMPANY_CONFLICT");
        assertThat(error.details()).isEqualTo("RUC " + RUC + " is already registered");
    }

    @Test
    void anyOtherCreateFailureIsAGenericErrorWithoutTheExceptionText() {
        when(buyers.existsByRuc(RUC)).thenReturn(false);
        when(buyers.save(any(BuyerCompany.class)))
                .thenThrow(new RuntimeException("could not execute statement; SQL [insert into secret_table]"));

        var error = errorOf(buyerService.handle(createBuyer()));

        assertThat(error.code()).isEqualTo("UNEXPECTED_ERROR");
        assertThat(error.details()).isEqualTo("The buyer company could not be registered")
                .doesNotContainIgnoringCase("secret_table").doesNotContainIgnoringCase("sql");
        assertThat(error.message()).doesNotContainIgnoringCase("secret_table");
    }

    @Test
    void anyOtherBuyerUpdateFailureIsAGenericErrorWithoutTheExceptionText() {
        var existing = new BuyerCompany(new CreateBuyerCompanyCommand("Vieja SAC", RUC, null, null, null, null));
        existing.setId(9L);
        when(buyers.findById(9L)).thenReturn(Optional.of(existing));
        when(buyers.existsByRucAndIdNot(RUC, 9L)).thenReturn(false);
        when(buyers.save(any(BuyerCompany.class)))
                .thenThrow(new RuntimeException("NULL not allowed for column \"NAME\"; SQL [update buyer_companies]"));

        var error = errorOf(buyerService.handle(new UpdateBuyerCompanyCommand(9L, null, RUC, null, null, null, null)));

        assertThat(error.code()).isEqualTo("UNEXPECTED_ERROR");
        assertThat(error.details()).isEqualTo("The buyer company could not be updated")
                .doesNotContainIgnoringCase("NAME").doesNotContainIgnoringCase("sql");
        assertThat(error.message()).doesNotContainIgnoringCase("buyer_companies");
    }

    @Test
    void anyOtherProviderUpdateFailureIsAGenericError() {
        var existing = new ProviderCompany(new CreateProviderCompanyCommand("Vieja SAC", RUC, null, null, null, List.of(), null));
        existing.setId(4L);
        when(providers.findById(4L)).thenReturn(Optional.of(existing));
        when(providers.existsByRucAndIdNot(RUC, 4L)).thenReturn(false);
        when(providers.save(any(ProviderCompany.class))).thenThrow(new RuntimeException("update provider_companies secret"));

        var error = errorOf(providerService.handle(new UpdateProviderCompanyCommand(4L, null, RUC, null, null, null, List.of(), null)));

        assertThat(error.details()).isEqualTo("The provider company could not be updated");
    }

    @Test
    void anUpdateOfAnUnknownCompanyStillAnswersNotFoundAndNotAGenericError() {
        when(buyers.findById(404L)).thenReturn(Optional.empty());

        var error = errorOf(buyerService.handle(new UpdateBuyerCompanyCommand(404L, "X", RUC, null, null, null, null)));

        assertThat(error.code()).endsWith("_NOT_FOUND");
    }

    @Test
    void anyOtherProviderCreateFailureIsAGenericError() {
        var command = new CreateProviderCompanyCommand("Nueva SAC", RUC, null, null, null, List.of(), null);
        when(providers.existsByRuc(RUC)).thenReturn(false);
        when(providers.save(any(ProviderCompany.class))).thenThrow(new RuntimeException("insert into secret_table"));

        var error = errorOf(providerService.handle(command));

        assertThat(error.details()).isEqualTo("The provider company could not be registered");
    }
}
