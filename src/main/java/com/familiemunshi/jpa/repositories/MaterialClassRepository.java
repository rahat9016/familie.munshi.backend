package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.MaterialClassDao;
import com.familiemunshi.service.support.PlmListRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface MaterialClassRepository extends PlmListRepository<MaterialClassDao> {

    @Override
    @Query("SELECT COALESCE(MAX(x.position), -1) FROM MaterialClassDao x")
    int maxPosition();

    boolean existsByMaterialTypeAndNameIgnoreCaseAndIdNot(String materialType, String name, UUID id);
}
