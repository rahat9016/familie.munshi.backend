package com.familiemunshi.service.entities;

import com.familiemunshi.service.enums.ChatSenderType;
import com.familiemunshi.service.enums.ChatStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

/** userId is null for guests. */
@Builder
public record ChatConversation(
        UUID id,
        UUID userId,
        String name,
        String email,
        String phone,
        String ipAddress,
        String userAgent,
        ChatStatus status,
        ChatSenderType lastSender,
        Instant lastMessageAt,
        Instant createdAt
) {
}
