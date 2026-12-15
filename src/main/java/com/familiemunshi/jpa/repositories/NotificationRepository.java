package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.NotificationDao;
import com.familiemunshi.service.enums.NotificationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<NotificationDao, UUID> {

    /**
     * Who may see notification n. Evaluated on every read against the user's
     * CURRENT roles, so losing a branch role also hides its notifications.
     * Must match UserBranchRoleRepository.findNotificationRecipientIds and
     * UserPlatformRoleRepository.findUserIdsWithPermission, which answer the
     * same question for the realtime push.
     */
    String VISIBLE_TO_USER = """
            (
                :superAdmin = true
                OR n.recipient.id = :userId
                OR EXISTS (
                    SELECT 1
                    FROM UserBranchRoleDao ubr
                    JOIN ubr.role role
                    LEFT JOIN role.permissions permission
                    WHERE ubr.user.id = :userId
                      AND ubr.branch.id = n.branch.id
                      AND ubr.user.isActive = true
                      AND ubr.branch.isActive = true
                      AND role.isActive = true
                      AND role.scope = com.familiemunshi.service.enums.RoleScope.BRANCH
                      AND role.branch.id = ubr.branch.id
                      AND (n.requiredPermission IS NULL OR permission.name = n.requiredPermission)
                )
                OR (
                    n.branch.id IS NULL
                    AND n.recipient.id IS NULL
                    AND EXISTS (
                        SELECT 1
                        FROM UserPlatformRoleDao upr
                        JOIN upr.role platformRole
                        JOIN platformRole.permissions platformPermission
                        WHERE upr.user.id = :userId
                          AND upr.user.isActive = true
                          AND platformRole.isActive = true
                          AND platformRole.scope = com.familiemunshi.service.enums.RoleScope.PLATFORM
                          AND platformRole.branch IS NULL
                          AND platformPermission.name = n.requiredPermission
                    )
                )
            )
            """;

    String UNREAD_BY_USER = """
            NOT EXISTS (
                SELECT 1
                FROM NotificationReadDao r
                WHERE r.notificationId = n.id
                  AND r.userId = :userId
            )
            """;

    String FILTERS = """
            (:filterBranch = false OR n.branch.id = :branchId)
            AND (:filterCategory = false OR n.category = :category)
            AND (:unreadOnly = false OR
            """ + UNREAD_BY_USER + ")";

    @EntityGraph(attributePaths = "branch")
    @Query(
            value = "SELECT n FROM NotificationDao n WHERE " + VISIBLE_TO_USER + " AND " + FILTERS,
            countQuery = "SELECT COUNT(n) FROM NotificationDao n WHERE " + VISIBLE_TO_USER + " AND " + FILTERS
    )
    Page<NotificationDao> findVisible(
            @Param("userId") UUID userId,
            @Param("superAdmin") boolean superAdmin,
            @Param("filterBranch") boolean filterBranch,
            @Param("branchId") UUID branchId,
            @Param("filterCategory") boolean filterCategory,
            @Param("category") NotificationCategory category,
            @Param("unreadOnly") boolean unreadOnly,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "branch")
    @Query("SELECT n FROM NotificationDao n WHERE n.id = :id AND " + VISIBLE_TO_USER)
    Optional<NotificationDao> findVisibleById(
            @Param("id") UUID id,
            @Param("userId") UUID userId,
            @Param("superAdmin") boolean superAdmin
    );

    @Query("SELECT COUNT(n) FROM NotificationDao n WHERE " + VISIBLE_TO_USER + " AND " + UNREAD_BY_USER)
    long countUnread(
            @Param("userId") UUID userId,
            @Param("superAdmin") boolean superAdmin
    );

    @Modifying
    @Query("INSERT INTO NotificationReadDao (notificationId, userId, readAt) "
            + "SELECT n.id, reader.id, :readAt FROM NotificationDao n, UserDao reader "
            + "WHERE reader.id = :userId AND " + VISIBLE_TO_USER + " AND " + UNREAD_BY_USER
            + " ON CONFLICT DO NOTHING")
    int markAllRead(
            @Param("userId") UUID userId,
            @Param("superAdmin") boolean superAdmin,
            @Param("readAt") Instant readAt
    );
}
