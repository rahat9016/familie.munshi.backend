package com.familiemunshi.service.entities;

import com.familiemunshi.service.enums.ChatSenderType;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record ChatMessage(
        UUID id,
        UUID conversationId,
        ChatSenderType senderType,
        String senderName,
        String body,
        Instant createdAt
) {
}
