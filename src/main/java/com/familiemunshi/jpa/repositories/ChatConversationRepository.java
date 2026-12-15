package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.ChatConversationDao;
import com.familiemunshi.service.enums.ChatStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatConversationRepository extends JpaRepository<ChatConversationDao, UUID> {

    List<ChatConversationDao> findByUser_IdOrderByLastMessageAtDesc(UUID userId);

    Optional<ChatConversationDao> findByGuestTokenHash(String guestTokenHash);

    long countByIpAddressAndCreatedAtAfter(String ipAddress, Instant after);

    String FILTERS = """
            WHERE (:filterStatus = false OR c.status = :status)
            AND (
                LOWER(c.name) LIKE :searchPattern ESCAPE '!'
                OR LOWER(c.email) LIKE :searchPattern ESCAPE '!'
            )
            """;

    @Query(
            value = "SELECT c FROM ChatConversationDao c " + FILTERS,
            countQuery = "SELECT COUNT(c) FROM ChatConversationDao c " + FILTERS
    )
    Page<ChatConversationDao> findAllByFilters(
            @Param("filterStatus") boolean filterStatus,
            @Param("status") ChatStatus status,
            @Param("searchPattern") String searchPattern,
            Pageable pageable
    );
}
