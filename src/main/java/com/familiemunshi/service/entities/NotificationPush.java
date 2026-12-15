package com.familiemunshi.service.entities;

import java.util.Set;
import java.util.UUID;

/** Published inside the transaction; delivered to sockets after commit. */
public record NotificationPush(
        Set<UUID> recipientIds,
        Notification notification
) {
}
