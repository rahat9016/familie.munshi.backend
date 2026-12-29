package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.PlmFileDao;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlmFileRepository extends JpaRepository<PlmFileDao, String> {
}
