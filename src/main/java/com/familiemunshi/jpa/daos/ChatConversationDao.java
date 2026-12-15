package com.familiemunshi.jpa.daos;

import com.familiemunshi.common.utils.UuidV7Generator;
import com.familiemunshi.service.enums.ChatSenderType;
import com.familiemunshi.service.enums.ChatStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "chat_conversations",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_chat_conversations_guest_token",
                columnNames = "guest_token_hash"
        ),
        indexes = {
                @Index(name = "idx_chat_conversations_last", columnList = "last_message_at"),
                @Index(name = "idx_chat_conversations_user", columnList = "user_id"),
                @Index(name = "idx_chat_conversations_ip_created", columnList = "ip_address,created_at")
        }
)
public class ChatConversationDao {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    /** Set when the visitor was logged in; otherwise guestTokenHash is set. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", updatable = false)
    private UserDao user;

    @Column(name = "guest_token_hash", updatable = false, length = 64)
    private String guestTokenHash;

    @Column(nullable = false, updatable = false, length = 250)
    private String name;

    @Column(nullable = false, updatable = false)
    private String email;

    @Column(updatable = false, length = 20)
    private String phone;

    @Column(name = "ip_address", nullable = false, updatable = false, length = 45)
    private String ipAddress;

    @Column(name = "user_agent", updatable = false, length = 512)
    private String userAgent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_sender", nullable = false, length = 20)
    private ChatSenderType lastSender;

    @Column(name = "last_message_at", nullable = false)
    private Instant lastMessageAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UuidV7Generator.generate();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
