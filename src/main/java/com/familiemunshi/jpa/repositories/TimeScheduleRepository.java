package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.TimeScheduleDao;
import com.familiemunshi.service.support.PlmListRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface TimeScheduleRepository extends PlmListRepository<TimeScheduleDao> {

    @Override
    @Query("SELECT COALESCE(MAX(x.position), -1) FROM TimeScheduleDao x")
    int maxPosition();

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
}
