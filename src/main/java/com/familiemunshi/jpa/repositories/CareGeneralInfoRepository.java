package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.CareGeneralInfoDao;
import com.familiemunshi.service.support.PlmListRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface CareGeneralInfoRepository extends PlmListRepository<CareGeneralInfoDao> {

    @Override
    @Query("SELECT COALESCE(MAX(x.position), -1) FROM CareGeneralInfoDao x")
    int maxPosition();

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    @Query(value = "SELECT nextval('care_general_info_code_seq')", nativeQuery = true)
    long nextCode();
}
