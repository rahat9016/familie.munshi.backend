package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.jpa.daos.AttachmentDao;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/** File attached to a PLM row. `type` is the extension label ("PDF"), as the admin panel shows it. */
public record AttachmentResponse(
        UUID id,
        String name,
        String type,
        String contentType,
        long size,
        int version,
        String description,
        String addedBy,
        Instant createdAt,
        Instant updatedAt
) {
    public static AttachmentResponse of(AttachmentDao a) {
        return new AttachmentResponse(a.getId(), a.getFileName(), extensionLabel(a.getFileName()), a.getContentType(),
                a.getSizeBytes(), a.getVersion(), a.getDescription(), a.getAddedBy() == null ? "" : a.getAddedBy(),
                a.getCreatedAt(), a.getUpdatedAt());
    }

    public static String extensionLabel(String fileName) {
        int i = fileName == null ? -1 : fileName.lastIndexOf('.');
        return i > 0 && i < fileName.length() - 1 ? fileName.substring(i + 1).toUpperCase(Locale.ROOT) : "FILE";
    }
}
