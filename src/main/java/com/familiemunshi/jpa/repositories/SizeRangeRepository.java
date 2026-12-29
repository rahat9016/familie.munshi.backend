package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.SizeRangeDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface SizeRangeRepository extends JpaRepository<SizeRangeDao, UUID> {

    List<SizeRangeDao> findAllByOrderByPositionAscCreatedAtAsc();

    @Query("SELECT COALESCE(MAX(x.position), -1) FROM SizeRangeDao x")
    int maxPosition();

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    @Query("SELECT x.name FROM SizeRangeDao x")
    List<String> findAllNames();
}
