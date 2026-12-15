package com.familiemunshi.service.entities;

import com.familiemunshi.service.enums.NotificationCategory;
import com.familiemunshi.service.enums.NotificationType;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/** A notification as seen by one user; readAt is null while unread. */
@Builder
public record Notification(
        UUID id,
        NotificationCategory category,
        NotificationType type,
        UUID branchId,
        String branchName,
        String title,
        String body,
        UUID referenceId,
        Instant createdAt,
        Instant readAt
) {
}
