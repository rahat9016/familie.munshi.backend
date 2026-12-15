package com.familiemunshi.jpa.repositories;

import com.familiemunshi.jpa.daos.ChatMessageDao;
import com.familiemunshi.service.enums.ChatSenderType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessageDao, UUID> {

    Page<ChatMessageDao> findByConversation_Id(UUID conversationId, Pageable pageable);

    long countByConversation_IdAndSenderTypeAndCreatedAtAfter(
            UUID conversationId,
            ChatSenderType senderType,
            Instant after
    );
}
