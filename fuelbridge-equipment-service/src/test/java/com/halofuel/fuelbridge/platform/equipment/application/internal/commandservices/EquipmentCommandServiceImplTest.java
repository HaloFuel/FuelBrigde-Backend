package com.halofuel.fuelbridge.platform.equipment.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.equipment.application.outboundservices.EquipmentOrders;
import com.halofuel.fuelbridge.platform.equipment.domain.model.aggregates.Equipment;
import com.halofuel.fuelbridge.platform.equipment.domain.model.commands.DeleteEquipmentCommand;
import com.halofuel.fuelbridge.platform.equipment.domain.repositories.EquipmentRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Deleting equipment (TS-25): unknown equipment is reported as not found and equipment
 * still referenced by an active fuel order in Ordering is not deleted (Scenario 3, T10.06).
 */
class EquipmentCommandServiceImplTest {

    private static final long EQUIPMENT_ID = 305L;
    private static final long COMPANY_ID = 101L;

    private EquipmentRepository repository;
    private EquipmentOrders equipmentOrders;
    private EquipmentCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(EquipmentRepository.class);
        equipmentOrders = mock(EquipmentOrders.class);
        service = new EquipmentCommandServiceImpl(repository, equipmentOrders);
    }

    @Test
    void deletesEquipmentWithoutActiveOrders() {
        when(repository.findById(EQUIPMENT_ID)).thenReturn(Optional.of(equipmentOfCompany(COMPANY_ID)));
        when(equipmentOrders.hasActiveOrders(COMPANY_ID, EQUIPMENT_ID)).thenReturn(false);

        var result = service.handle(new DeleteEquipmentCommand(EQUIPMENT_ID));

        var success = assertInstanceOf(Result.Success.class, result);
        assertEquals(EQUIPMENT_ID, success.value());
        verify(repository).deleteById(EQUIPMENT_ID);
    }

    @Test
    void rejectsDeletionWhenTheEquipmentHasActiveOrders() {
        when(repository.findById(EQUIPMENT_ID)).thenReturn(Optional.of(equipmentOfCompany(COMPANY_ID)));
        when(equipmentOrders.hasActiveOrders(COMPANY_ID, EQUIPMENT_ID)).thenReturn(true);

        var result = service.handle(new DeleteEquipmentCommand(EQUIPMENT_ID));

        var failure = assertInstanceOf(Result.Failure.class, result);
        var error = assertInstanceOf(ApplicationError.class, failure.error());
        assertEquals("EQUIPMENT_CONFLICT", error.code());
        verify(repository, never()).deleteById(any());
    }

    @Test
    void reportsUnknownEquipmentWithoutAskingOrdering() {
        when(repository.findById(EQUIPMENT_ID)).thenReturn(Optional.empty());

        var result = service.handle(new DeleteEquipmentCommand(EQUIPMENT_ID));

        var failure = assertInstanceOf(Result.Failure.class, result);
        var error = assertInstanceOf(ApplicationError.class, failure.error());
        assertEquals("EQUIPMENT_NOT_FOUND", error.code());
        verifyNoInteractions(equipmentOrders);
        verify(repository, never()).deleteById(any());
    }

    private static Equipment equipmentOfCompany(long companyId) {
        var equipment = new Equipment();
        equipment.setId(EQUIPMENT_ID);
        equipment.setCompanyId(companyId);
        return equipment;
    }
}
