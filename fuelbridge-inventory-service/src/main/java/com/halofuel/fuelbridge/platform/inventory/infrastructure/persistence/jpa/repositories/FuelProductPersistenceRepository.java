package com.halofuel.fuelbridge.platform.inventory.infrastructure.persistence.jpa.repositories;

import com.halofuel.fuelbridge.platform.inventory.infrastructure.persistence.jpa.entities.FuelProductPersistenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FuelProductPersistenceRepository extends JpaRepository<FuelProductPersistenceEntity, Long> {
    List<FuelProductPersistenceEntity> findByProviderId(Long providerId);

    Optional<FuelProductPersistenceEntity> findByIdAndProviderId(Long id, Long providerId);

    // Legacy rows with no active flag are published, matching the persistence assembler's existing convention.
    @Query("select p from FuelProductPersistenceEntity p where p.active = true or p.active is null")
    List<FuelProductPersistenceEntity> findAllActive();

    @Query("select p from FuelProductPersistenceEntity p where p.id = :id and (p.active = true or p.active is null)")
    Optional<FuelProductPersistenceEntity> findActiveById(@Param("id") Long id);

    @Query("select p from FuelProductPersistenceEntity p where p.providerId = :providerId and (p.active = true or p.active is null)")
    List<FuelProductPersistenceEntity> findActiveByProviderId(@Param("providerId") Long providerId);
}
