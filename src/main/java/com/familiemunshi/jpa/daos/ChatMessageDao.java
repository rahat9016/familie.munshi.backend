package com.familiemunshi.jpa.daos;

import com.familiemunshi.common.utils.UuidV7Generator;
import com.familiemunshi.service.enums.ChatSenderType;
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
        name = "chat_messages",
        indexes = @Index(
                name = "idx_chat_messages_conversation_created",
                columnList = "conversation_id,created_at"
        )
)
public class ChatMessageDao {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false, updatable = false)
    private ChatConversationDao conversation;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false, updatable = false, length = 20)
    private ChatSenderType senderType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_user_id", updatable = false)
    private UserDao senderUser;

    @Column(name = "sender_name", nullable = false, updatable = false, length = 250)
    private String senderName;

    @Column(nullable = false, updatable = false, columnDefinition = "TEXT")
    private String body;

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
