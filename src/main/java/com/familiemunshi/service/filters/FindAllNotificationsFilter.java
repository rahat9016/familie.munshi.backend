package com.familiemunshi.service.filters;

import com.familiemunshi.service.enums.NotificationCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class FindAllNotificationsFilter {
    @Schema(description = "Only notifications of this branch", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private UUID branchId;

    @Schema(description = "Only notifications of this category", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private NotificationCategory category;

    @Schema(description = "Only unread notifications", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private Boolean unreadOnly;
}
