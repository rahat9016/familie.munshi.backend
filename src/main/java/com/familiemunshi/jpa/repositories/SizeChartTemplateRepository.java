package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.SizeChartTemplateDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface SizeChartTemplateRepository extends JpaRepository<SizeChartTemplateDao, UUID> {

    List<SizeChartTemplateDao> findAllByOrderByPositionAscCreatedAtAsc();

    @Query("SELECT COALESCE(MAX(x.position), -1) FROM SizeChartTemplateDao x")
    int maxPosition();

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    boolean existsBySizeRangeId(UUID sizeRangeId);

    @Query("SELECT x.name FROM SizeChartTemplateDao x")
    List<String> findAllNames();
}
