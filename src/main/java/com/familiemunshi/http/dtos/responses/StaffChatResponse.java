package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.ChatConversation;
import com.familiemunshi.service.enums.ChatSenderType;
import com.familiemunshi.service.enums.ChatStatus;

import java.time.Instant;
import java.util.UUID;

/** Includes the visitor's personal data: return it from staff endpoints only. */
public record StaffChatResponse(
        UUID id,
        boolean guest,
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
    public static StaffChatResponse from(ChatConversation chat) {
        return new StaffChatResponse(
                chat.id(),
                chat.userId() == null,
                chat.userId(),
                chat.name(),
                chat.email(),
                chat.phone(),
                chat.ipAddress(),
                chat.userAgent(),
                chat.status(),
                chat.lastSender(),
                chat.lastMessageAt(),
                chat.createdAt()
        );
    }
}
