package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.StartedChat;
import io.swagger.v3.oas.annotations.media.Schema;

public record StartedChatResponse(
        VisitorChatResponse conversation,
        ChatMessageResponse message,
        @Schema(description = "Guests only, shown once. Send it as X-Chat-Token. Null for logged-in visitors.")
        String chatToken
) {
    public static StartedChatResponse from(StartedChat started) {
        return new StartedChatResponse(
                VisitorChatResponse.from(started.conversation()),
                ChatMessageResponse.from(started.message()),
                started.chatToken()
        );
    }
}
