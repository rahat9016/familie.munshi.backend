package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.SendChatMessageRequest;
import com.familiemunshi.http.dtos.requests.StartChatRequest;
import com.familiemunshi.http.dtos.responses.*;
import com.familiemunshi.service.ChatService;
import com.familiemunshi.service.entities.ChatMessage;
import com.familiemunshi.service.entities.ChatVisitor;
import com.familiemunshi.service.entities.StartedChat;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Website Chat", description = "Visitor side of the chat. Logged-in visitors use their access token, "
        + "guests the X-Chat-Token header with the token returned when the chat was started.")
@RestController
@RequestMapping(API_BASE + CHAT)
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping(CONVERSATIONS)
    @Operation(summary = "Start a chat with its first message (public).")
    public ResponseEntity<SuccessResponse<StartedChatResponse>> startChat(
            @Valid @RequestBody StartChatRequest request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
            HttpServletRequest httpRequest,
            Authentication authentication) {

        StartedChat started = chatService.startChat(
                userId(authentication),
                request.toEntity(httpRequest.getRemoteAddr(), userAgent));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.of("Chat started successfully", StartedChatResponse.from(started)));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping(CONVERSATIONS + "/mine")
    @Operation(summary = "Chats of the logged-in visitor.")
    public ResponseEntity<SuccessResponse<List<VisitorChatResponse>>> getMyChats(Authentication authentication) {
        return ResponseEntity.ok(SuccessResponse.of(
                "Chats retrieved successfully",
                chatService.getMyChats(userId(authentication)).stream().map(VisitorChatResponse::from).toList()));
    }

    @GetMapping(CONVERSATIONS + ID)
    @Operation(summary = "Get my chat.")
    public ResponseEntity<SuccessResponse<VisitorChatResponse>> getChat(
            @PathVariable UUID id,
            @RequestHeader(value = CHAT_TOKEN_HEADER, required = false) String chatToken,
            Authentication authentication) {

        return ResponseEntity.ok(SuccessResponse.of(
                "Chat retrieved successfully",
                VisitorChatResponse.from(chatService.getChatAsVisitor(id, visitor(authentication, chatToken)))));
    }

    @GetMapping(CONVERSATIONS + ID + MESSAGES)
    @Operation(summary = "Messages of my chat, newest first.")
    public ResponseEntity<PaginatedResponse<ChatMessageResponse>> getMessages(
            @PathVariable UUID id,
            @RequestHeader(value = CHAT_TOKEN_HEADER, required = false) String chatToken,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size,
            Authentication authentication) {

        Page<ChatMessage> messages = chatService.getMessagesAsVisitor(
                id, visitor(authentication, chatToken), newestFirst(page, size));
        return ResponseEntity.ok(PaginatedResponse.of(
                "Messages retrieved successfully", messages,
                messages.getContent().stream().map(ChatMessageResponse::from).toList()));
    }

    @PostMapping(CONVERSATIONS + ID + MESSAGES)
    @Operation(summary = "Send a message in my chat.")
    public ResponseEntity<SuccessResponse<ChatMessageResponse>> sendMessage(
            @PathVariable UUID id,
            @RequestHeader(value = CHAT_TOKEN_HEADER, required = false) String chatToken,
            @Valid @RequestBody SendChatMessageRequest request,
            Authentication authentication) {

        ChatMessage message = chatService.sendAsVisitor(
                id, visitor(authentication, chatToken), request.message());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.of("Message sent successfully", ChatMessageResponse.from(message)));
    }

    static PageRequest newestFirst(int page, int size) {
        return PageRequest.of(page - 1, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
    }

    private ChatVisitor visitor(Authentication authentication, String chatToken) {
        return new ChatVisitor(userId(authentication), chatToken);
    }

    /** Null for guests: Spring passes no Authentication for anonymous requests. */
    private UUID userId(Authentication authentication) {
        return authentication == null ? null : UUID.fromString(authentication.getName());
    }
}
