package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.MaterialDao;
import com.familiemunshi.service.support.PlmListRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface MaterialRepository extends PlmListRepository<MaterialDao> {

    @Override
    @Query("SELECT COALESCE(MAX(x.position), -1) FROM MaterialDao x")
    int maxPosition();

    @Query(value = "SELECT nextval('material_code_seq')", nativeQuery = true)
    long nextCode();
}
