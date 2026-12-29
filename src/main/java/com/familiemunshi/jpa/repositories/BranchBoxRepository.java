package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.BranchBoxDao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BranchBoxRepository extends JpaRepository<BranchBoxDao, UUID> {

    List<BranchBoxDao> findAllByBranchIdOrderByCreatedAtAsc(UUID branchId);

    @Query("SELECT COUNT(b) > 0 FROM BranchBoxDao b WHERE b.branchId = :branchId AND LOWER(b.code) = LOWER(:code) "
            + "AND (:exceptId IS NULL OR b.id <> :exceptId)")
    boolean codeTaken(@Param("branchId") UUID branchId, @Param("code") String code, @Param("exceptId") UUID exceptId);

    /** Locks the box so concurrent moves on it run one after another. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM BranchBoxDao b WHERE b.id = :id")
    Optional<BranchBoxDao> lockById(@Param("id") UUID id);
}
