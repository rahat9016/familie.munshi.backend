package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.PomDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface PomRepository extends JpaRepository<PomDao, UUID> {

    List<PomDao> findAllByOrderByPositionAscCreatedAtAsc();

    @Query("SELECT COALESCE(MAX(x.position), -1) FROM PomDao x")
    int maxPosition();

    boolean existsByCodeIgnoreCaseAndIdNot(String code, UUID id);
}
