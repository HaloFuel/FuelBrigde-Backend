package com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.adapters;

import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.BuyerCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.aggregates.ProviderCompany;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.exceptions.DuplicateRucException;
import com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.entities.BuyerCompanyPersistenceEntity;
import com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.entities.ProviderCompanyPersistenceEntity;
import com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.repositories.BuyerCompanyPersistenceRepository;
import com.halofuel.fuelbridge.platform.iam.infrastructure.persistence.jpa.repositories.ProviderCompanyPersistenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @summary Pruebas unitarias de la traducción de la violación de integridad en los adaptadores de empresas.
 * @remarks Con un repositorio JPA simulado que lanza DataIntegrityViolationException (la misma excepción para
 * una violación de unicidad y de NOT NULL), verifica que solo se traduce a DuplicateRucException cuando la base
 * confirma que otra empresa tiene el RUC, que la excepción de dominio no arrastra SQL en su mensaje y que
 * cualquier otro fallo se relanza intacto.
 * @author HaloFuel
 */
class CompanyRepositoryDuplicateRucTranslationTest {

    private static final String RUC = "20880000501";
    private static final String SQL_LEAK = "could not execute statement [Unique index or primary key violation: "
            + "\"PUBLIC.CONSTRAINT_INDEX_D ON PUBLIC.BUYER_COMPANIES(RUC)\"]; SQL statement: insert into buyer_companies";

    private BuyerCompanyPersistenceRepository buyerJpa;
    private BuyerCompanyRepositoryImpl buyers;
    private ProviderCompanyPersistenceRepository providerJpa;
    private ProviderCompanyRepositoryImpl providers;

    @BeforeEach
    void setUp() {
        buyerJpa = mock(BuyerCompanyPersistenceRepository.class);
        buyers = new BuyerCompanyRepositoryImpl(buyerJpa);
        providerJpa = mock(ProviderCompanyPersistenceRepository.class);
        providers = new ProviderCompanyRepositoryImpl(providerJpa);
    }

    private BuyerCompany newBuyer() {
        return new BuyerCompany(new CreateBuyerCompanyCommand("Nueva SAC", RUC, null, null, null, null));
    }

    private ProviderCompany newProvider() {
        return new ProviderCompany(new CreateProviderCompanyCommand("Nueva SAC", RUC, null, null, null, List.of(), null));
    }

    @Test
    void aNewBuyerWhoseRucIsNowHeldBecomesADuplicateRucException() {
        var original = new DataIntegrityViolationException(SQL_LEAK);
        when(buyerJpa.save(any(BuyerCompanyPersistenceEntity.class))).thenThrow(original);
        when(buyerJpa.existsByRuc(RUC)).thenReturn(true);

        assertThatThrownBy(() -> buyers.save(newBuyer()))
                .isInstanceOfSatisfying(DuplicateRucException.class, e -> {
                    assertThat(e.getRuc()).isEqualTo(RUC);
                    assertThat(e.getMessage()).isEqualTo("RUC " + RUC + " is already registered")
                            .doesNotContainIgnoringCase("sql").doesNotContainIgnoringCase("insert")
                            .doesNotContainIgnoringCase("buyer_companies");
                    // The cause is kept for the server log, not for the response.
                    assertThat(e.getCause()).isSameAs(original);
                });
        verify(buyerJpa, never()).existsByRucAndIdNot(anyString(), anyLong());
    }

    @Test
    void anExistingBuyerIsComparedAgainstTheOtherCompaniesOnly() {
        var existing = newBuyer();
        existing.setId(7L);
        when(buyerJpa.save(any(BuyerCompanyPersistenceEntity.class))).thenThrow(new DataIntegrityViolationException(SQL_LEAK));
        when(buyerJpa.existsByRucAndIdNot(RUC, 7L)).thenReturn(true);

        assertThatThrownBy(() -> buyers.save(existing)).isInstanceOf(DuplicateRucException.class);
        verify(buyerJpa, never()).existsByRuc(anyString());
    }

    @Test
    void aViolationNotCausedByTheRucIsRethrownUntouched() {
        var original = new DataIntegrityViolationException("NULL not allowed for column \"NAME\"");
        when(buyerJpa.save(any(BuyerCompanyPersistenceEntity.class))).thenThrow(original);
        when(buyerJpa.existsByRuc(RUC)).thenReturn(false);

        assertThatThrownBy(() -> buyers.save(newBuyer())).isSameAs(original);
    }

    @Test
    void aViolationWithoutRucIsRethrownWithoutAskingTheDatabase() {
        var original = new DataIntegrityViolationException("NULL not allowed for column \"RUC\"");
        when(buyerJpa.save(any(BuyerCompanyPersistenceEntity.class))).thenThrow(original);
        var withoutRuc = new BuyerCompany(new CreateBuyerCompanyCommand("Sin RUC SAC", null, null, null, null, null));

        assertThatThrownBy(() -> buyers.save(withoutRuc)).isSameAs(original);
        verify(buyerJpa, never()).existsByRuc(anyString());
    }

    @Test
    void aNewProviderWhoseRucIsNowHeldBecomesADuplicateRucException() {
        when(providerJpa.save(any(ProviderCompanyPersistenceEntity.class))).thenThrow(new DataIntegrityViolationException(SQL_LEAK));
        when(providerJpa.existsByRuc(RUC)).thenReturn(true);

        assertThatThrownBy(() -> providers.save(newProvider()))
                .isInstanceOfSatisfying(DuplicateRucException.class, e ->
                        assertThat(e.getMessage()).isEqualTo("RUC " + RUC + " is already registered")
                                .doesNotContainIgnoringCase("sql").doesNotContainIgnoringCase("provider_companies"));
    }

    @Test
    void aProviderViolationNotCausedByTheRucIsRethrownUntouched() {
        var original = new DataIntegrityViolationException("NULL not allowed for column \"NAME\"");
        when(providerJpa.save(any(ProviderCompanyPersistenceEntity.class))).thenThrow(original);
        when(providerJpa.existsByRuc(RUC)).thenReturn(false);

        assertThatThrownBy(() -> providers.save(newProvider())).isSameAs(original);
    }
}
