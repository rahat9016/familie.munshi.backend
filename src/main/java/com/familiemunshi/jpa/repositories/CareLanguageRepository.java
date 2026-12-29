package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.CareLanguageDao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CareLanguageRepository extends JpaRepository<CareLanguageDao, UUID> {

    List<CareLanguageDao> findAllByOrderByCreatedAtAsc();

    boolean existsByNameIgnoreCase(String name);
}
