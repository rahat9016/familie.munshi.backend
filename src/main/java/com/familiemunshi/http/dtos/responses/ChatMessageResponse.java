package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.ChatMessage;
import com.familiemunshi.service.enums.ChatSenderType;

import java.time.Instant;
import java.util.UUID;

/** Same shape over REST and over the websocket. Visitors receive it, so it holds no contact data. */
public record ChatMessageResponse(
        UUID id,
        UUID conversationId,
        ChatSenderType senderType,
        String senderName,
        String body,
        Instant createdAt
) {
    public static ChatMessageResponse from(ChatMessage message) {
        return new ChatMessageResponse(
                message.id(),
                message.conversationId(),
                message.senderType(),
                message.senderName(),
                message.body(),
                message.createdAt()
        );
    }
}
