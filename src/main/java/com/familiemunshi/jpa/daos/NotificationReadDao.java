package com.familiemunshi.jpa.daos;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@IdClass(NotificationReadDao.Key.class)
@Table(
        name = "notification_reads",
        indexes = @Index(name = "idx_notification_reads_user", columnList = "user_id")
)
public class NotificationReadDao {

    @Id
    @Column(name = "notification_id", nullable = false, updatable = false)
    private UUID notificationId;

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "read_at", nullable = false, updatable = false)
    private Instant readAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private UUID notificationId;
        private UUID userId;
    }
}
