package com.familiemunshi.service.entities;

import lombok.Builder;

/** Name, email and phone are taken from the account instead when the visitor is logged in. */
@Builder
public record StartChat(
        String name,
        String email,
        String phone,
        String message,
        String ipAddress,
        String userAgent
) {
}
