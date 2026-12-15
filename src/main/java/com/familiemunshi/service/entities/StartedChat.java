package com.familiemunshi.service.entities;

/** chatToken is only present for guests and cannot be retrieved again. */
public record StartedChat(ChatConversation conversation, ChatMessage message, String chatToken) {
}
