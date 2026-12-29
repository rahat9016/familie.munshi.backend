package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.CellCommentDao;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CellCommentRepository extends JpaRepository<CellCommentDao, UUID> {

    Optional<CellCommentDao> findByOwnerTypeAndOwnerIdAndRowKeyAndColumnKey(
            CellCommentOwnerType ownerType, UUID ownerId, String rowKey, String columnKey);

    List<CellCommentDao> findAllByOwnerTypeAndOwnerIdIn(CellCommentOwnerType ownerType, Collection<UUID> ownerIds);

    @Modifying
    @Query("DELETE FROM CellCommentDao c WHERE c.ownerType = :ownerType AND c.ownerId IN :ownerIds")
    void deleteAllByOwner(@Param("ownerType") CellCommentOwnerType ownerType,
                          @Param("ownerIds") Collection<UUID> ownerIds);

    @Modifying
    @Query("DELETE FROM CellCommentDao c WHERE c.ownerType = :ownerType AND c.ownerId = :ownerId "
            + "AND c.rowKey <> '' AND c.rowKey NOT IN :keep")
    void deleteSubRowsNotIn(@Param("ownerType") CellCommentOwnerType ownerType,
                            @Param("ownerId") UUID ownerId,
                            @Param("keep") Collection<String> keep);

    @Modifying
    @Query("DELETE FROM CellCommentDao c WHERE c.ownerType = :ownerType AND c.ownerId = :ownerId AND c.rowKey <> ''")
    void deleteAllSubRows(@Param("ownerType") CellCommentOwnerType ownerType, @Param("ownerId") UUID ownerId);
}
