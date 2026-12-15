package com.familiemunshi.service.entities;

import java.util.UUID;

/** How a visitor proves who they are: an account (userId) or a guest chat token. Either may be null. */
public record ChatVisitor(UUID userId, String chatToken) {
}
