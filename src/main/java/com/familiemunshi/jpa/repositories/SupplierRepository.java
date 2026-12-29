package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.SupplierDao;
import com.familiemunshi.service.enums.SupplierState;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface SupplierRepository extends JpaRepository<SupplierDao, UUID> {

    String FILTER_WHERE = """
            WHERE (LOWER(s.name) LIKE :searchPattern ESCAPE '!'
                OR LOWER(s.code) LIKE :searchPattern ESCAPE '!'
                OR LOWER(COALESCE(s.email, '')) LIKE :searchPattern ESCAPE '!'
                OR LOWER(COALESCE(s.address, '')) LIKE :searchPattern ESCAPE '!'
                OR LOWER(COALESCE(s.country, '')) LIKE :searchPattern ESCAPE '!'
                OR LOWER(COALESCE(s.typeOfProduct, '')) LIKE :searchPattern ESCAPE '!'
                OR LOWER(COALESCE(s.portOfOrigin, '')) LIKE :searchPattern ESCAPE '!')
            AND (:state IS NULL OR s.state = :state)
            """;

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    List<SupplierDao> findAllByOrderByPositionAscCreatedAtDesc();

    @Query(
            value = "SELECT s FROM SupplierDao s " + FILTER_WHERE,
            countQuery = "SELECT COUNT(s) FROM SupplierDao s " + FILTER_WHERE
    )
    Page<SupplierDao> findAllByFilters(
            @Param("searchPattern") String searchPattern,
            @Param("state") SupplierState state,
            Pageable pageable
    );

    @Query(value = "SELECT nextval('supplier_code_seq')", nativeQuery = true)
    long nextCode();

    @Query("SELECT COALESCE(MIN(s.position), 0) FROM SupplierDao s")
    int minPosition();
}
