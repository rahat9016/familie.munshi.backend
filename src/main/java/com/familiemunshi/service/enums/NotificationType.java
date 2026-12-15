package com.familiemunshi.service.enums;

import lombok.Getter;

/**
 * Every kind of notification. To add one, add a constant here and call
 * NotificationService from the service where the event happens.
 *
 * requiredPermission limits which staff of a branch receive a branch
 * notification; null means everyone with an active role in the branch.
 */
@Getter
public enum NotificationType {
    ORDER_PLACED(NotificationCategory.ORDER, PermissionCode.ORDER_READ),
    ORDER_STATUS_CHANGED(NotificationCategory.ORDER, PermissionCode.ORDER_READ),
    ORDER_CANCELLED(NotificationCategory.ORDER, PermissionCode.ORDER_READ),

    MESSAGE_RECEIVED(NotificationCategory.MESSAGE, null),

    BRANCH_CREATED(NotificationCategory.BRANCH, null),

    USER_CREATED(NotificationCategory.USER, PermissionCode.USER_READ);

    private final NotificationCategory category;
    private final PermissionCode requiredPermission;

    NotificationType(NotificationCategory category, PermissionCode requiredPermission) {
        this.category = category;
        this.requiredPermission = requiredPermission;
    }
}
