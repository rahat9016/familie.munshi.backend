package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.NotificationReadDao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface NotificationReadRepository
        extends JpaRepository<NotificationReadDao, NotificationReadDao.Key> {

    List<NotificationReadDao> findByUserIdAndNotificationIdIn(
            UUID userId,
            Collection<UUID> notificationIds
    );

    /** Keeps the first read time; safe when two tabs mark the same row. */
    @Modifying
    @Query(value = """
            INSERT INTO notification_reads (notification_id, user_id, read_at)
            VALUES (:notificationId, :userId, :readAt)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    void markRead(
            @Param("notificationId") UUID notificationId,
            @Param("userId") UUID userId,
            @Param("readAt") Instant readAt
    );
}
