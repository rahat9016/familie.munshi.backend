package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.SupplierDocumentDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface SupplierDocumentRepository extends JpaRepository<SupplierDocumentDao, UUID> {

    List<SupplierDocumentDao> findAllBySupplierIdOrderByPositionAscCreatedAtAsc(UUID supplierId);

    Optional<SupplierDocumentDao> findByIdAndSupplierId(UUID id, UUID supplierId);

    boolean existsByIdAndSupplierId(UUID id, UUID supplierId);

    boolean existsBySupplierIdAndFileNameIgnoreCaseAndIdNot(UUID supplierId, String fileName, UUID id);

    @Query("SELECT COALESCE(MAX(d.position), -1) FROM SupplierDocumentDao d WHERE d.supplierId = :supplierId")
    int maxPosition(@Param("supplierId") UUID supplierId);
}
