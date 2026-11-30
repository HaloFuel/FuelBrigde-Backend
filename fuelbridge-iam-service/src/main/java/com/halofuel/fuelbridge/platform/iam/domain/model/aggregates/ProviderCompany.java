package com.halofuel.fuelbridge.platform.iam.domain.model.aggregates;

import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateProviderCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.Ruc;
import com.halofuel.fuelbridge.platform.shared.domain.model.aggregates.AbstractDomainAggregateRoot;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class ProviderCompany extends AbstractDomainAggregateRoot<ProviderCompany> {

    private Long id;
    private String name;
    private String ruc;
    private Double rating;
    private String address;
    private String phone;
    private List<String> fuelTypesOffered = new ArrayList<>();
    private String description;

    public ProviderCompany(CreateProviderCompanyCommand command) {
        this.name = command.name();
        this.ruc = Ruc.normalize(command.ruc());
        this.rating = command.rating();
        this.address = command.address();
        this.phone = command.phone();
        this.fuelTypesOffered = command.fuelTypesOffered() != null ? new ArrayList<>(command.fuelTypesOffered()) : new ArrayList<>();
        this.description = command.description();
    }

    /**
     * Replaces every editable field (a total replacement: what the command leaves null is cleared). The RUC
     * is normalised here, exactly as in the constructor, so the caller reads it back already normalised.
     * The generated {@link #setRuc} stays raw on purpose: it only rehydrates what the database holds.
     */
    public ProviderCompany replaceWith(UpdateProviderCompanyCommand command) {
        this.name = command.name();
        this.ruc = Ruc.normalize(command.ruc());
        this.rating = command.rating();
        this.address = command.address();
        this.phone = command.phone();
        this.fuelTypesOffered = command.fuelTypesOffered() != null ? new ArrayList<>(command.fuelTypesOffered()) : new ArrayList<>();
        this.description = command.description();
        return this;
    }
}
