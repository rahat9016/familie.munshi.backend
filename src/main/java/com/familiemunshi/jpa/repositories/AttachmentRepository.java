package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.AttachmentDao;
import com.familiemunshi.service.enums.CellCommentOwnerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<AttachmentDao, UUID> {

    List<AttachmentDao> findAllByOwnerTypeAndOwnerIdOrderByPositionAscCreatedAtAsc(CellCommentOwnerType ownerType, UUID ownerId);

    List<AttachmentDao> findAllByOwnerTypeAndOwnerIdInOrderByPositionAscCreatedAtAsc(CellCommentOwnerType ownerType,
                                                                                    Collection<UUID> ownerIds);

    Optional<AttachmentDao> findByIdAndOwnerTypeAndOwnerId(UUID id, CellCommentOwnerType ownerType, UUID ownerId);

    @Query("SELECT COALESCE(MAX(a.position), -1) FROM AttachmentDao a WHERE a.ownerType = :ownerType AND a.ownerId = :ownerId")
    int maxPosition(@Param("ownerType") CellCommentOwnerType ownerType, @Param("ownerId") UUID ownerId);
}
