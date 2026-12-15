package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.Notification;
import com.familiemunshi.service.enums.NotificationCategory;
import com.familiemunshi.service.enums.NotificationType;

import java.time.Instant;
import java.util.UUID;

/** Same shape over REST and over the websocket. */
public record NotificationResponse(
        UUID id,
        NotificationCategory category,
        NotificationType type,
        UUID branchId,
        String branchName,
        String title,
        String body,
        UUID referenceId,
        Instant createdAt,
        boolean read,
        Instant readAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.id(),
                notification.category(),
                notification.type(),
                notification.branchId(),
                notification.branchName(),
                notification.title(),
                notification.body(),
                notification.referenceId(),
                notification.createdAt(),
                notification.readAt() != null,
                notification.readAt()
        );
    }
}
