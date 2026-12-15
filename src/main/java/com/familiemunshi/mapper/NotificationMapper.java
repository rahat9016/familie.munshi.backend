package com.familiemunshi.mapper;

import com.familiemunshi.jpa.daos.NotificationDao;
import com.familiemunshi.service.entities.Notification;

import java.time.Instant;

public class NotificationMapper {

    private NotificationMapper() {
        throw new IllegalStateException("Utility class should not be instantiated");
    }

    public static Notification toEntity(NotificationDao dao, Instant readAt) {
        if (dao == null) return null;

        return Notification.builder()
                .id(dao.getId())
                .category(dao.getCategory())
                .type(dao.getType())
                .branchId(dao.getBranch() == null ? null : dao.getBranch().getId())
                .branchName(dao.getBranch() == null ? null : dao.getBranch().getName())
                .title(dao.getTitle())
                .body(dao.getBody())
                .referenceId(dao.getReferenceId())
                .createdAt(dao.getCreatedAt())
                .readAt(readAt)
                .build();
    }
}
