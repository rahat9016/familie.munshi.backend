package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.PlaybookOptionDao;
import com.familiemunshi.service.support.PlmListRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface PlaybookOptionRepository extends PlmListRepository<PlaybookOptionDao> {

    @Override
    @Query("SELECT COALESCE(MAX(x.position), -1) FROM PlaybookOptionDao x")
    int maxPosition();

    boolean existsByTypeIgnoreCaseAndNameIgnoreCaseAndIdNot(String type, String name, UUID id);
}
