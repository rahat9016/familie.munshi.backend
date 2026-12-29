package com.familiemunshi.service.support;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.List;
import java.util.UUID;

/** Repository of an ordered PLM grid; sub-interfaces add `maxPosition()` with their own @Query. */
@NoRepositoryBean
public interface PlmListRepository<D extends PlmListRow> extends JpaRepository<D, UUID> {

    List<D> findAllByOrderByPositionAscCreatedAtAsc();

    int maxPosition();
}
