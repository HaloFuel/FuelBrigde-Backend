package com.halofuel.fuelbridge.platform.equipment.application.internal.commandservices;

import com.halofuel.fuelbridge.platform.equipment.application.commandservices.EquipmentCommandService;
import com.halofuel.fuelbridge.platform.equipment.domain.model.aggregates.Equipment;
import com.halofuel.fuelbridge.platform.equipment.domain.model.commands.CreateEquipmentCommand;
import com.halofuel.fuelbridge.platform.equipment.application.outboundservices.EquipmentOrders;
import com.halofuel.fuelbridge.platform.equipment.domain.model.commands.DeleteEquipmentCommand;
import com.halofuel.fuelbridge.platform.equipment.domain.model.commands.ReceiveFuelCommand;
import com.halofuel.fuelbridge.platform.equipment.domain.model.commands.UpdateEquipmentCommand;
import com.halofuel.fuelbridge.platform.equipment.domain.repositories.EquipmentRepository;
import com.halofuel.fuelbridge.platform.shared.application.result.ApplicationError;
import com.halofuel.fuelbridge.platform.shared.application.result.Result;
import org.springframework.stereotype.Service;

@Service
public class EquipmentCommandServiceImpl implements EquipmentCommandService {

    private final EquipmentRepository equipmentRepository;
    private final EquipmentOrders equipmentOrders;

    public EquipmentCommandServiceImpl(EquipmentRepository equipmentRepository,
                                       EquipmentOrders equipmentOrders) {
        this.equipmentRepository = equipmentRepository;
        this.equipmentOrders = equipmentOrders;
    }

    @Override
    public Result<Equipment, ApplicationError> handle(CreateEquipmentCommand command) {
        var equipment = new Equipment(command);
        var saved = equipmentRepository.save(equipment);
        return Result.success(saved);
    }

    @Override
    public Result<Equipment, ApplicationError> handle(UpdateEquipmentCommand command) {
        var existing = equipmentRepository.findById(command.equipmentId());
        if (existing.isEmpty()) {
            return Result.failure(ApplicationError.notFound("Equipment", command.equipmentId().toString()));
        }
        var equipment = existing.get();
        equipment.update(command);
        var saved = equipmentRepository.save(equipment);
        return Result.success(saved);
    }

    @Override
    public Result<Equipment, ApplicationError> handle(ReceiveFuelCommand command) {
        var quantity = command.quantity();
        if (quantity == null || !Double.isFinite(quantity) || quantity <= 0) {
            return Result.failure(ApplicationError.validationError("quantity",
                    "Received fuel quantity must be greater than zero"));
        }
        var existing = equipmentRepository.findById(command.equipmentId());
        if (existing.isEmpty()) {
            return Result.failure(ApplicationError.notFound("Equipment", command.equipmentId().toString()));
        }
        var equipment = existing.get();
        equipment.receiveFuel(quantity);
        return Result.success(equipmentRepository.save(equipment));
    }

    @Override
    public Result<Long, ApplicationError> handle(DeleteEquipmentCommand command) {
        var existing = equipmentRepository.findById(command.equipmentId());
        if (existing.isEmpty()) {
            return Result.failure(ApplicationError.notFound("Equipment", command.equipmentId().toString()));
        }
        // TS-25 Scenario 3: equipment still referenced by an open fuel order cannot be deleted.
        if (equipmentOrders.hasActiveOrders(existing.get().getCompanyId(), command.equipmentId())) {
            return Result.failure(ApplicationError.conflict("Equipment",
                    "Equipment %d has active fuel orders and cannot be deleted".formatted(command.equipmentId())));
        }
        equipmentRepository.deleteById(command.equipmentId());
        return Result.success(command.equipmentId());
    }
}
