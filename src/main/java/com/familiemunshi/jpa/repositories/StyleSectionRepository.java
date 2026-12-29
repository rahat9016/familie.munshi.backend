package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.StyleSectionDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StyleSectionRepository extends JpaRepository<StyleSectionDao, UUID> {

    List<StyleSectionDao> findAllByStyleId(UUID styleId);

    Optional<StyleSectionDao> findByStyleIdAndSection(UUID styleId, String section);

    /** Locked for a server-side read-modify-write (e.g. order → PO sync). */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StyleSectionDao s WHERE s.styleId = :styleId AND s.section = :section")
    Optional<StyleSectionDao> lockSection(@Param("styleId") UUID styleId, @Param("section") String section);

    List<StyleSectionDao> findAllBySection(String section);

    List<StyleSectionDao> findAllByStyleIdIn(Collection<UUID> styleIds);

    List<StyleSectionDao> findAllBySectionAndStyleIdIn(String section, Collection<UUID> styleIds);

    /** Style id + the SKU element whose production / sample variant or style SKU equals `code`. */
    @Query(value = """
            SELECT CAST(ss.style_id AS varchar) AS style_id, CAST(e.value AS varchar) AS sku
            FROM style_sections ss, jsonb_array_elements(ss.data) e
            WHERE ss.section = 'styleSkus' AND jsonb_typeof(ss.data) = 'array'
              AND (e.value ->> 'variantProduction' = :code OR e.value ->> 'variantSample' = :code
                   OR e.value ->> 'styleSku' = :code)
            LIMIT 1
            """, nativeQuery = true)
    List<Object[]> findSku(@Param("code") String code);

    /** Style id + the style document with this id. */
    @Query(value = """
            SELECT CAST(ss.style_id AS varchar) AS style_id, CAST(e.value AS varchar) AS doc
            FROM style_sections ss, jsonb_array_elements(ss.data) e
            WHERE ss.section = 'documents' AND jsonb_typeof(ss.data) = 'array' AND e.value ->> 'id' = :id
            LIMIT 1
            """, nativeQuery = true)
    List<Object[]> findDocument(@Param("id") String id);
}
