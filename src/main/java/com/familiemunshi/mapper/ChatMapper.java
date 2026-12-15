package com.familiemunshi.mapper;

import com.familiemunshi.jpa.daos.ChatConversationDao;
import com.familiemunshi.jpa.daos.ChatMessageDao;
import com.familiemunshi.service.entities.ChatConversation;
import com.familiemunshi.service.entities.ChatMessage;

public class ChatMapper {

    private ChatMapper() {
        throw new IllegalStateException("Utility class should not be instantiated");
    }

    public static ChatConversation toEntity(ChatConversationDao dao) {
        if (dao == null) return null;

        return ChatConversation.builder()
                .id(dao.getId())
                .userId(dao.getUser() == null ? null : dao.getUser().getId())
                .name(dao.getName())
                .email(dao.getEmail())
                .phone(dao.getPhone())
                .ipAddress(dao.getIpAddress())
                .userAgent(dao.getUserAgent())
                .status(dao.getStatus())
                .lastSender(dao.getLastSender())
                .lastMessageAt(dao.getLastMessageAt())
                .createdAt(dao.getCreatedAt())
                .build();
    }

    public static ChatMessage toEntity(ChatMessageDao dao) {
        if (dao == null) return null;

        return ChatMessage.builder()
                .id(dao.getId())
                .conversationId(dao.getConversation().getId())
                .senderType(dao.getSenderType())
                .senderName(dao.getSenderName())
                .body(dao.getBody())
                .createdAt(dao.getCreatedAt())
                .build();
    }
}
