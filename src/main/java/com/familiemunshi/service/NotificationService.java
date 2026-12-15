package com.familiemunshi.service;

import com.familiemunshi.jpa.daos.BranchDao;
import com.familiemunshi.jpa.daos.NotificationDao;
import com.familiemunshi.jpa.daos.NotificationReadDao;
import com.familiemunshi.jpa.daos.UserDao;
import com.familiemunshi.jpa.repositories.BranchRepository;
import com.familiemunshi.jpa.repositories.NotificationReadRepository;
import com.familiemunshi.jpa.repositories.NotificationRepository;
import com.familiemunshi.jpa.repositories.UserBranchRoleRepository;
import com.familiemunshi.jpa.repositories.UserPlatformRoleRepository;
import com.familiemunshi.jpa.repositories.UserRepository;
import com.familiemunshi.mapper.NotificationMapper;
import com.familiemunshi.service.entities.Notification;
import com.familiemunshi.service.entities.NotificationPush;
import com.familiemunshi.service.enums.NotificationCategory;
import com.familiemunshi.service.enums.NotificationType;
import com.familiemunshi.service.exceptions.BranchNotFoundException;
import com.familiemunshi.service.exceptions.NotificationNotFoundException;
import com.familiemunshi.service.exceptions.UserNotFoundException;
import com.familiemunshi.service.filters.FindAllNotificationsFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Stores notifications and pushes them to connected users.
 *
 * The notify* methods join the caller's transaction: if the order (or other
 * change) rolls back, no notification is stored or sent. Super admins receive
 * every notification regardless of audience.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationReadRepository notificationReadRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final UserBranchRoleRepository userBranchRoleRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;
    private final ApplicationEventPublisher eventPublisher;

    // ======================================
    // SENDING
    // ======================================

    /** Notifies the staff of one branch. Orders must always use this method. */
    public Notification notifyBranch(
            NotificationType type,
            UUID branchId,
            String title,
            String body,
            UUID referenceId
    ) {
        BranchDao branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new BranchNotFoundException(branchId));
        String requiredPermission = type.getRequiredPermission() == null
                ? null
                : type.getRequiredPermission().getCode();

        NotificationDao notification = newNotification(type, title, body, referenceId);
        notification.setBranch(branch);
        notification.setRequiredPermission(requiredPermission);

        return saveAndPush(
                notification,
                userBranchRoleRepository.findNotificationRecipientIds(branchId, requiredPermission)
        );
    }

    /** Notifies a single user, e.g. about a direct message. */
    public Notification notifyUser(
            NotificationType type,
            UUID recipientId,
            String title,
            String body,
            UUID referenceId
    ) {
        requireNotBranchOnly(type);
        UserDao recipient = userRepository.findById(recipientId)
                .orElseThrow(() -> new UserNotFoundException(recipientId.toString()));

        NotificationDao notification = newNotification(type, title, body, referenceId);
        notification.setRecipient(recipient);

        return saveAndPush(notification, List.of(recipientId));
    }

    /**
     * Notifies everyone whose platform role holds the type's required
     * permission, in any branch. Super admins are always included.
     */
    public Notification notifyPlatformStaff(
            NotificationType type,
            String title,
            String body,
            UUID referenceId
    ) {
        requireNotBranchOnly(type);
        if (type.getRequiredPermission() == null) {
            throw new IllegalArgumentException(type + " has no required permission");
        }
        String requiredPermission = type.getRequiredPermission().getCode();

        NotificationDao notification = newNotification(type, title, body, referenceId);
        notification.setRequiredPermission(requiredPermission);

        return saveAndPush(
                notification,
                userPlatformRoleRepository.findUserIdsWithPermission(requiredPermission)
        );
    }

    /** Notifies super admins only. */
    public Notification notifySuperAdmins(
            NotificationType type,
            String title,
            String body,
            UUID referenceId
    ) {
        requireNotBranchOnly(type);

        return saveAndPush(newNotification(type, title, body, referenceId), List.of());
    }

    // ======================================
    // READING
    // ======================================

    @Transactional(readOnly = true)
    public Page<Notification> getNotifications(
            UUID userId,
            FindAllNotificationsFilter filter,
            Pageable pageable
    ) {
        Page<NotificationDao> notifications = notificationRepository.findVisible(
                userId,
                userPlatformRoleRepository.isSuperAdmin(userId),
                filter.getBranchId() != null,
                filter.getBranchId(),
                filter.getCategory() != null,
                filter.getCategory(),
                Boolean.TRUE.equals(filter.getUnreadOnly()),
                pageable
        );

        List<UUID> ids = notifications.map(NotificationDao::getId).getContent();
        Map<UUID, Instant> readTimes = notificationReadRepository
                .findByUserIdAndNotificationIdIn(userId, ids)
                .stream()
                .collect(Collectors.toMap(
                        NotificationReadDao::getNotificationId,
                        NotificationReadDao::getReadAt
                ));

        return notifications.map(dao -> NotificationMapper.toEntity(dao, readTimes.get(dao.getId())));
    }

    @Transactional(readOnly = true)
    public long countUnread(UUID userId) {
        return notificationRepository.countUnread(userId, userPlatformRoleRepository.isSuperAdmin(userId));
    }

    public void markRead(UUID userId, UUID notificationId) {
        // Reported as "not found" when it belongs to another branch, so its existence is not leaked.
        notificationRepository
                .findVisibleById(notificationId, userId, userPlatformRoleRepository.isSuperAdmin(userId))
                .orElseThrow(() -> new NotificationNotFoundException(notificationId));

        notificationReadRepository.markRead(notificationId, userId, Instant.now());
    }

    public void markAllRead(UUID userId) {
        notificationRepository.markAllRead(
                userId,
                userPlatformRoleRepository.isSuperAdmin(userId),
                Instant.now()
        );
    }

    // ======================================
    // HELPERS
    // ======================================

    private void requireNotBranchOnly(NotificationType type) {
        if (type.getCategory() == NotificationCategory.ORDER) {
            throw new IllegalArgumentException(type + " must be sent to a branch");
        }
    }

    private NotificationDao newNotification(NotificationType type, String title, String body, UUID referenceId) {
        return NotificationDao.builder()
                .category(type.getCategory())
                .type(type)
                .title(title)
                .body(body)
                .referenceId(referenceId)
                .build();
    }

    private Notification saveAndPush(NotificationDao dao, Collection<UUID> audience) {
        Notification notification = NotificationMapper.toEntity(notificationRepository.save(dao), null);

        Set<UUID> recipientIds = new HashSet<>(audience);
        recipientIds.addAll(userPlatformRoleRepository.findSuperAdminIds());
        eventPublisher.publishEvent(new NotificationPush(recipientIds, notification));

        return notification;
    }
}
