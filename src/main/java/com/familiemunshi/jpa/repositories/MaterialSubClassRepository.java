package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.MaterialSubClassDao;
import com.familiemunshi.service.support.PlmListRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface MaterialSubClassRepository extends PlmListRepository<MaterialSubClassDao> {

    @Override
    @Query("SELECT COALESCE(MAX(x.position), -1) FROM MaterialSubClassDao x")
    int maxPosition();

    boolean existsByClassIdAndNameIgnoreCaseAndIdNot(UUID classId, String name, UUID id);
}
