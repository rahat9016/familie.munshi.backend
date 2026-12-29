package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.StyleColorwayDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface StyleColorwayRepository extends JpaRepository<StyleColorwayDao, StyleColorwayDao.Key> {

    List<StyleColorwayDao> findAllByStyleIdOrderByPositionAscCreatedAtAsc(UUID styleId);

    @Query("SELECT COALESCE(MAX(l.position), -1) FROM StyleColorwayDao l WHERE l.styleId = :styleId")
    int maxPosition(@Param("styleId") UUID styleId);

    /** Every link as (style number, colorway id), for screens that look across styles. */
    @Query(value = """
            SELECT s.style_number, CAST(l.colorway_id AS varchar)
            FROM style_colorways l JOIN styles s ON s.id = l.style_id
            ORDER BY s.style_number, l.position, l.created_at
            """, nativeQuery = true)
    List<Object[]> allLinks();

    @Query(value = """
            SELECT s.style_number FROM style_colorways l JOIN styles s ON s.id = l.style_id
            WHERE l.colorway_id = :colorwayId ORDER BY s.style_number
            """, nativeQuery = true)
    List<String> stylesOf(@Param("colorwayId") UUID colorwayId);
}
