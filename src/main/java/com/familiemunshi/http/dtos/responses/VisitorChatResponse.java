package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.ChatConversation;
import com.familiemunshi.service.enums.ChatSenderType;
import com.familiemunshi.service.enums.ChatStatus;

import java.time.Instant;
import java.util.UUID;

public record VisitorChatResponse(
        UUID id,
        ChatStatus status,
        ChatSenderType lastSender,
        Instant lastMessageAt,
        Instant createdAt
) {
    public static VisitorChatResponse from(ChatConversation chat) {
        return new VisitorChatResponse(
                chat.id(),
                chat.status(),
                chat.lastSender(),
                chat.lastMessageAt(),
                chat.createdAt()
        );
    }
}
