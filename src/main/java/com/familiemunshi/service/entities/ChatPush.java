package com.familiemunshi.service.entities;

import java.util.Set;

/** Published inside the transaction; delivered to the named websocket users after commit. */
public record ChatPush(Set<String> recipients, ChatMessage message) {
}
