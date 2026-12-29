package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.SizeDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface SizeRepository extends JpaRepository<SizeDao, UUID> {

    List<SizeDao> findAllByOrderByPositionAscCreatedAtAsc();

    @Query("SELECT COALESCE(MAX(x.position), -1) FROM SizeDao x")
    int maxPosition();

    boolean existsByDimensionTypeAndNameIgnoreCaseAndIdNot(String dimensionType, String name, UUID id);
}
