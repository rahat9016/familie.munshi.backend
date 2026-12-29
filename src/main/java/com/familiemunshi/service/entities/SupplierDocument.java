package com.familiemunshi.service.entities;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record SupplierDocument(
        UUID id,
        UUID supplierId,
        String fileKey,
        String fileName,
        String contentType,
        long sizeBytes,
        int position,
        String addedBy,
        Instant createdAt
) {
}
