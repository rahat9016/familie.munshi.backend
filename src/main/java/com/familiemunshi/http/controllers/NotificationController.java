package com.familiemunshi.http.controllers;

import com.familiemunshi.http.dtos.responses.NotificationResponse;
import com.familiemunshi.http.dtos.responses.PaginatedResponse;
import com.familiemunshi.http.dtos.responses.SuccessResponse;
import com.familiemunshi.http.dtos.responses.UnreadCountResponse;
import com.familiemunshi.service.NotificationService;
import com.familiemunshi.service.entities.Notification;
import com.familiemunshi.service.filters.FindAllNotificationsFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.familiemunshi.common.utils.Constants.*;

@Tag(name = "Notifications", description = "Notifications of the authenticated user. "
        + "Branch staff see only their own branches; super admins see everything.")
@RestController
@RequestMapping(API_BASE + NOTIFICATIONS)
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @Operation(summary = "Get my notifications, newest first.", responses = {
            @ApiResponse(responseCode = "200", description = "Notifications retrieved."),
            @ApiResponse(responseCode = "401", description = "Unauthenticated.")
    })
    public ResponseEntity<PaginatedResponse<NotificationResponse>> getNotifications(
            @Valid @ParameterObject FindAllNotificationsFilter filter,
            @Parameter(description = "Page number starting from 1", example = "1")
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @Parameter(description = "Records per page, maximum 100", example = "20")
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {

        Pageable pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<Notification> notifications =
                notificationService.getNotifications(userId(authentication), filter, pageable);

        List<NotificationResponse> response = notifications.getContent().stream()
                .map(NotificationResponse::from)
                .toList();

        return ResponseEntity.ok(PaginatedResponse.of(
                "Notifications retrieved successfully", notifications, response));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get my unread notification count.", responses = {
            @ApiResponse(responseCode = "200", description = "Unread count retrieved."),
            @ApiResponse(responseCode = "401", description = "Unauthenticated.")
    })
    public ResponseEntity<SuccessResponse<UnreadCountResponse>> getUnreadCount(Authentication authentication) {
        return ResponseEntity.ok(SuccessResponse.of(
                "Unread count retrieved successfully",
                new UnreadCountResponse(notificationService.countUnread(userId(authentication)))));
    }

    @PatchMapping(ID + "/read")
    @Operation(summary = "Mark one of my notifications as read.", responses = {
            @ApiResponse(responseCode = "200", description = "Notification marked as read."),
            @ApiResponse(responseCode = "404", description = "Notification not found or not visible to me."),
            @ApiResponse(responseCode = "401", description = "Unauthenticated.")
    })
    public ResponseEntity<SuccessResponse<Void>> markRead(@PathVariable UUID id, Authentication authentication) {
        notificationService.markRead(userId(authentication), id);
        return ResponseEntity.ok(SuccessResponse.of("Notification marked as read", null));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Mark all my notifications as read.", responses = {
            @ApiResponse(responseCode = "200", description = "All notifications marked as read."),
            @ApiResponse(responseCode = "401", description = "Unauthenticated.")
    })
    public ResponseEntity<SuccessResponse<Void>> markAllRead(Authentication authentication) {
        notificationService.markAllRead(userId(authentication));
        return ResponseEntity.ok(SuccessResponse.of("All notifications marked as read", null));
    }

    private UUID userId(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }
}
