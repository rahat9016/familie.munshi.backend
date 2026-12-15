package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.requests.SendChatMessageRequest;
import com.familiemunshi.http.dtos.responses.*;
import com.familiemunshi.service.ChatService;
import com.familiemunshi.service.entities.ChatConversation;
import com.familiemunshi.service.entities.ChatMessage;
import com.familiemunshi.service.filters.FindAllChatsFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Staff Chat", description = "Staff side of the website chat. Requires a platform role with "
        + "CHAT_READ to view and CHAT_REPLY to answer or close. Not limited by branch.")
@RestController
@RequestMapping(API_BASE + CHAT + STAFF + CONVERSATIONS)
@PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CHAT_READ')")
@RequiredArgsConstructor
public class StaffChatController {

    private final ChatService chatService;

    @GetMapping
    @Operation(summary = "Get chats, most recently active first.")
    public ResponseEntity<PaginatedResponse<StaffChatResponse>> getChats(
            @Valid @ParameterObject FindAllChatsFilter filter,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        Page<ChatConversation> chats = chatService.getChatsAsStaff(
                filter,
                PageRequest.of(page - 1, size,
                        Sort.by(Sort.Order.desc("lastMessageAt"), Sort.Order.desc("id"))));
        return ResponseEntity.ok(PaginatedResponse.of(
                "Chats retrieved successfully", chats,
                chats.getContent().stream().map(StaffChatResponse::from).toList()));
    }

    @GetMapping(ID)
    @Operation(summary = "Get a chat with the visitor's details and IP address.")
    public ResponseEntity<SuccessResponse<StaffChatResponse>> getChat(@PathVariable UUID id) {

        return ResponseEntity.ok(SuccessResponse.of(
                "Chat retrieved successfully",
                StaffChatResponse.from(chatService.getChatAsStaff(id))));
    }

    @GetMapping(ID + MESSAGES)
    @Operation(summary = "Messages of a chat, newest first.")
    public ResponseEntity<PaginatedResponse<ChatMessageResponse>> getMessages(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {

        Page<ChatMessage> messages = chatService.getMessagesAsStaff(
                id, ChatController.newestFirst(page, size));
        return ResponseEntity.ok(PaginatedResponse.of(
                "Messages retrieved successfully", messages,
                messages.getContent().stream().map(ChatMessageResponse::from).toList()));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CHAT_READ') "
            + "and @permissionAuthorizationService.hasPermission(authentication, 'CHAT_REPLY')")
    @PostMapping(ID + MESSAGES)
    @Operation(summary = "Reply to the visitor; requires CHAT_REPLY.")
    public ResponseEntity<SuccessResponse<ChatMessageResponse>> reply(
            @PathVariable UUID id,
            @Valid @RequestBody SendChatMessageRequest request,
            Authentication authentication) {

        ChatMessage message = chatService.replyAsStaff(
                id, UUID.fromString(authentication.getName()), request.message());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.of("Message sent successfully", ChatMessageResponse.from(message)));
    }

    @PreAuthorize("@permissionAuthorizationService.hasPermission(authentication, 'CHAT_READ') "
            + "and @permissionAuthorizationService.hasPermission(authentication, 'CHAT_REPLY')")
    @PatchMapping(ID + "/close")
    @Operation(summary = "Close a chat; requires CHAT_REPLY. A new message reopens it.")
    public ResponseEntity<SuccessResponse<StaffChatResponse>> close(@PathVariable UUID id) {

        return ResponseEntity.ok(SuccessResponse.of(
                "Chat closed successfully",
                StaffChatResponse.from(chatService.closeAsStaff(id))));
    }
}
