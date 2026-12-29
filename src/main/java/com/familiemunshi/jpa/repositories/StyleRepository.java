package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.StyleDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StyleRepository extends JpaRepository<StyleDao, UUID> {

    Optional<StyleDao> findByStyleNumber(String styleNumber);

    boolean existsByStyleNumber(String styleNumber);

    List<StyleDao> findAllByOrderByCreatedAtDesc();

    List<StyleDao> findAllByStyleNumberIn(Collection<String> styleNumbers);

    @Query(value = "SELECT nextval('style_number_seq')", nativeQuery = true)
    long nextNumber();
}
