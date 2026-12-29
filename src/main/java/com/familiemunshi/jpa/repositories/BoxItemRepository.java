package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.BoxItemDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface BoxItemRepository extends JpaRepository<BoxItemDao, BoxItemDao.Key> {

    List<BoxItemDao> findAllByBoxIdIn(Collection<UUID> boxIds);

    List<BoxItemDao> findAllByStyleNumber(String styleNumber);

    /** Boxes holding a SKU, fullest first (delivery picks from these). */
    List<BoxItemDao> findAllByStyleNumberAndColorwayAndSizeOrderByQtyDesc(String styleNumber, String colorway, String size);

    @Query("SELECT COALESCE(SUM(i.qty), 0) FROM BoxItemDao i WHERE i.styleNumber = :style")
    long piecesOf(@Param("style") String styleNumber);

    @Query("SELECT COALESCE(SUM(i.qty), 0) FROM BoxItemDao i WHERE i.boxId = :boxId")
    long piecesInBox(@Param("boxId") UUID boxId);
}
