package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.TooManyRequestsException;
import com.familiemunshi.common.utils.Util;
import com.familiemunshi.jpa.daos.ChatConversationDao;
import com.familiemunshi.jpa.daos.ChatMessageDao;
import com.familiemunshi.jpa.daos.UserDao;
import com.familiemunshi.jpa.repositories.ChatConversationRepository;
import com.familiemunshi.jpa.repositories.ChatMessageRepository;
import com.familiemunshi.jpa.repositories.UserPlatformRoleRepository;
import com.familiemunshi.jpa.repositories.UserRepository;
import com.familiemunshi.mapper.ChatMapper;
import com.familiemunshi.service.entities.ChatConversation;
import com.familiemunshi.service.entities.ChatMessage;
import com.familiemunshi.service.entities.ChatPush;
import com.familiemunshi.service.entities.ChatVisitor;
import com.familiemunshi.service.entities.StartChat;
import com.familiemunshi.service.entities.StartedChat;
import com.familiemunshi.service.enums.ChatSenderType;
import com.familiemunshi.service.enums.ChatStatus;
import com.familiemunshi.service.enums.NotificationType;
import com.familiemunshi.service.enums.PermissionCode;
import com.familiemunshi.service.exceptions.ChatNotFoundException;
import com.familiemunshi.service.exceptions.UserNotFoundException;
import com.familiemunshi.service.filters.FindAllChatsFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Website chat between a visitor (guest or logged in) and platform staff: super
 * admins and users whose platform role holds CHAT_READ / CHAT_REPLY. Staff
 * permissions are enforced by StaffChatController.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ChatService {

    // The visitor endpoints are public, so they are limited against spam.
    static final int MAX_NEW_CHATS_PER_IP_PER_HOUR = 10;
    static final int MAX_VISITOR_MESSAGES_PER_MINUTE = 20;

    private static final int MAX_IP_LENGTH = 45;
    private static final int MAX_USER_AGENT_LENGTH = 512;
    private static final int NOTIFICATION_PREVIEW_LENGTH = 150;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    // ======================================
    // VISITOR
    // ======================================

    /** @param userId the logged-in visitor, or null for a guest */
    public StartedChat startChat(UUID userId, StartChat request) {
        String ipAddress = truncate(request.ipAddress(), MAX_IP_LENGTH);
        Instant now = Instant.now();

        if (conversationRepository.countByIpAddressAndCreatedAtAfter(ipAddress, now.minus(Duration.ofHours(1)))
                >= MAX_NEW_CHATS_PER_IP_PER_HOUR) {
            throw new TooManyRequestsException("tooManyChats");
        }

        ChatConversationDao conversation = ChatConversationDao.builder()
                .ipAddress(ipAddress)
                .userAgent(truncate(request.userAgent(), MAX_USER_AGENT_LENGTH))
                .status(ChatStatus.OPEN)
                .lastSender(ChatSenderType.VISITOR)
                .lastMessageAt(now)
                .build();

        String chatToken = null;
        if (userId != null) {
            UserDao user = findUser(userId);
            conversation.setUser(user);
            conversation.setName(fullName(user));
            conversation.setEmail(user.getEmail());
            conversation.setPhone(user.getPhone());
        } else {
            if (isBlank(request.name()) || isBlank(request.email())) {
                throw new BadRequestException("chatGuestDetailsRequired");
            }
            chatToken = newChatToken();
            conversation.setGuestTokenHash(Util.sha256Hex(chatToken));
            conversation.setName(request.name().trim());
            conversation.setEmail(request.email().trim());
            conversation.setPhone(isBlank(request.phone()) ? null : request.phone().trim());
        }

        ChatConversationDao saved = conversationRepository.save(conversation);
        ChatMessage message = addMessage(
                saved, ChatSenderType.VISITOR, saved.getUser(), saved.getName(), request.message());
        notifyStaff(saved, message);

        return new StartedChat(ChatMapper.toEntity(saved), message, chatToken);
    }

    /** Chats of a logged-in visitor, on any device. */
    @Transactional(readOnly = true)
    public List<ChatConversation> getMyChats(UUID userId) {
        return conversationRepository.findByUser_IdOrderByLastMessageAtDesc(userId).stream()
                .map(ChatMapper::toEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public ChatConversation getChatAsVisitor(UUID conversationId, ChatVisitor visitor) {
        return ChatMapper.toEntity(findAsVisitor(conversationId, visitor));
    }

    @Transactional(readOnly = true)
    public Page<ChatMessage> getMessagesAsVisitor(UUID conversationId, ChatVisitor visitor, Pageable pageable) {
        findAsVisitor(conversationId, visitor);
        return messageRepository.findByConversation_Id(conversationId, pageable).map(ChatMapper::toEntity);
    }

    public ChatMessage sendAsVisitor(UUID conversationId, ChatVisitor visitor, String body) {
        ChatConversationDao conversation = findAsVisitor(conversationId, visitor);

        if (messageRepository.countByConversation_IdAndSenderTypeAndCreatedAtAfter(
                conversationId, ChatSenderType.VISITOR, Instant.now().minus(Duration.ofMinutes(1)))
                >= MAX_VISITOR_MESSAGES_PER_MINUTE) {
            throw new TooManyRequestsException("tooManyChatMessages");
        }

        // Ring the bell once per unanswered burst; the messages themselves all arrive live.
        boolean startsNewBurst = conversation.getLastSender() == ChatSenderType.STAFF
                || conversation.getStatus() == ChatStatus.CLOSED;

        ChatMessage message = addMessage(
                conversation, ChatSenderType.VISITOR, conversation.getUser(), conversation.getName(), body);
        if (startsNewBurst) {
            notifyStaff(conversation, message);
        }
        return message;
    }

    /** Websocket user name for a guest's chat token; empty when the token is unknown. */
    @Transactional(readOnly = true)
    public Optional<String> findGuestPrincipal(String chatToken) {
        return conversationRepository.findByGuestTokenHash(Util.sha256Hex(chatToken))
                .map(this::visitorPrincipal);
    }

    // ======================================
    // STAFF
    // ======================================

    @Transactional(readOnly = true)
    public Page<ChatConversation> getChatsAsStaff(FindAllChatsFilter filter, Pageable pageable) {
        return conversationRepository.findAllByFilters(
                filter.getStatus() != null,
                filter.getStatus(),
                Util.toSearchPattern(filter.getSearch()),
                pageable
        ).map(ChatMapper::toEntity);
    }

    @Transactional(readOnly = true)
    public ChatConversation getChatAsStaff(UUID conversationId) {
        return ChatMapper.toEntity(findConversation(conversationId));
    }

    @Transactional(readOnly = true)
    public Page<ChatMessage> getMessagesAsStaff(UUID conversationId, Pageable pageable) {
        findConversation(conversationId);
        return messageRepository.findByConversation_Id(conversationId, pageable).map(ChatMapper::toEntity);
    }

    public ChatMessage replyAsStaff(UUID conversationId, UUID staffId, String body) {
        ChatConversationDao conversation = findConversation(conversationId);

        boolean firstReply = conversation.getLastSender() == ChatSenderType.VISITOR;
        UserDao staff = findUser(staffId);

        // Visitors see this name, so only the first name is exposed.
        ChatMessage message = addMessage(
                conversation, ChatSenderType.STAFF, staff, staff.getFirstName(), body);

        if (firstReply && conversation.getUser() != null) {
            notificationService.notifyUser(
                    NotificationType.CHAT_MESSAGE,
                    conversation.getUser().getId(),
                    "New reply to your chat",
                    truncate(message.body(), NOTIFICATION_PREVIEW_LENGTH),
                    conversationId
            );
        }
        return message;
    }

    /** A later message from either side opens the chat again. */
    public ChatConversation closeAsStaff(UUID conversationId) {
        ChatConversationDao conversation = findConversation(conversationId);

        conversation.setStatus(ChatStatus.CLOSED);
        return ChatMapper.toEntity(conversation);
    }

    // ======================================
    // HELPERS
    // ======================================

    private ChatConversationDao findConversation(UUID conversationId) {
        return conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ChatNotFoundException(conversationId));
    }

    private ChatConversationDao findAsVisitor(UUID conversationId, ChatVisitor visitor) {
        ChatConversationDao conversation = findConversation(conversationId);
        if (!isOwner(conversation, visitor)) {
            throw new ChatNotFoundException(conversationId);
        }
        return conversation;
    }

    private boolean isOwner(ChatConversationDao conversation, ChatVisitor visitor) {
        if (conversation.getUser() != null) {
            return conversation.getUser().getId().equals(visitor.userId());
        }
        return visitor.chatToken() != null
                && conversation.getGuestTokenHash().equals(Util.sha256Hex(visitor.chatToken()));
    }

    private ChatMessage addMessage(
            ChatConversationDao conversation,
            ChatSenderType senderType,
            UserDao sender,
            String senderName,
            String body
    ) {
        Instant now = Instant.now();
        ChatMessage message = ChatMapper.toEntity(messageRepository.save(ChatMessageDao.builder()
                .conversation(conversation)
                .senderType(senderType)
                .senderUser(sender)
                .senderName(senderName)
                .body(body.trim())
                .createdAt(now)
                .build()));

        conversation.setLastSender(senderType);
        conversation.setLastMessageAt(now);
        conversation.setStatus(ChatStatus.OPEN);

        Set<String> recipients = new HashSet<>();
        recipients.add(visitorPrincipal(conversation));
        userPlatformRoleRepository.findSuperAdminIds().forEach(id -> recipients.add(id.toString()));
        userPlatformRoleRepository.findUserIdsWithPermission(PermissionCode.CHAT_READ.getCode())
                .forEach(id -> recipients.add(id.toString()));
        eventPublisher.publishEvent(new ChatPush(recipients, message));

        return message;
    }

    private void notifyStaff(ChatConversationDao conversation, ChatMessage message) {
        notificationService.notifyPlatformStaff(
                NotificationType.CHAT_MESSAGE,
                truncate("New message from " + conversation.getName(), NOTIFICATION_PREVIEW_LENGTH),
                truncate(message.body(), NOTIFICATION_PREVIEW_LENGTH),
                conversation.getId()
        );
    }

    private String visitorPrincipal(ChatConversationDao conversation) {
        return conversation.getUser() != null
                ? conversation.getUser().getId().toString()
                : "guest:" + conversation.getId();
    }

    private UserDao findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId.toString()));
    }

    private String fullName(UserDao user) {
        return user.getFirstName() + " " + user.getLastName();
    }

    private String newChatToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String truncate(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
