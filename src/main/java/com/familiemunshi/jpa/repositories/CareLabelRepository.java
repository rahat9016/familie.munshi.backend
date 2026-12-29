package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.CareLabelDao;
import com.familiemunshi.service.support.PlmListRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface CareLabelRepository extends PlmListRepository<CareLabelDao> {

    @Override
    @Query("SELECT COALESCE(MAX(x.position), -1) FROM CareLabelDao x")
    int maxPosition();

    boolean existsByNameIgnoreCaseAndCareTypeAndIdNot(String name, String careType, UUID id);

    @Query(value = "SELECT nextval('care_label_code_seq')", nativeQuery = true)
    long nextCode();
}
