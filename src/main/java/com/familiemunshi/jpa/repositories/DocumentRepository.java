package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.DocumentDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<DocumentDao, UUID> {

    List<DocumentDao> findAllBySectionOrderByPositionAscCreatedAtAsc(String section);

    @Query("SELECT COALESCE(MAX(d.position), -1) FROM DocumentDao d WHERE d.section = :section")
    int maxPosition(@Param("section") String section);

    boolean existsByCertificateNoAndIdNot(String certificateNo, UUID id);
}
