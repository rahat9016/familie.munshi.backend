package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.StockMoveDao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StockMoveRepository extends JpaRepository<StockMoveDao, UUID> {

    List<StockMoveDao> findAllByBoxIdOrderByMovedAtAsc(UUID boxId);
}
