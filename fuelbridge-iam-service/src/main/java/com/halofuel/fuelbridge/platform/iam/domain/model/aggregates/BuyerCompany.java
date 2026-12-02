package com.halofuel.fuelbridge.platform.iam.domain.model.aggregates;

import com.halofuel.fuelbridge.platform.iam.domain.model.commands.CreateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.commands.UpdateBuyerCompanyCommand;
import com.halofuel.fuelbridge.platform.iam.domain.model.valueobjects.Ruc;
import com.halofuel.fuelbridge.platform.shared.domain.model.aggregates.AbstractDomainAggregateRoot;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class BuyerCompany extends AbstractDomainAggregateRoot<BuyerCompany> {

    private Long id;
    private String name;
    private String ruc;
    private String sector;
    private String address;
    private String contactEmail;
    private String phone;

    public BuyerCompany(CreateBuyerCompanyCommand command) {
        this.name = command.name();
        this.ruc = Ruc.normalize(command.ruc());
        this.sector = command.sector();
        this.address = command.address();
        this.contactEmail = command.contactEmail();
        this.phone = command.phone();
    }

    /**
     * Replaces every editable field (a total replacement: what the command leaves null is cleared). The RUC
     * is normalised here, exactly as in the constructor, so the caller reads it back already normalised.
     * The generated {@link #setRuc} stays raw on purpose: it only rehydrates what the database holds.
     */
    public BuyerCompany replaceWith(UpdateBuyerCompanyCommand command) {
        this.name = command.name();
        this.ruc = Ruc.normalize(command.ruc());
        this.sector = command.sector();
        this.address = command.address();
        this.contactEmail = command.contactEmail();
        this.phone = command.phone();
        return this;
    }
}
