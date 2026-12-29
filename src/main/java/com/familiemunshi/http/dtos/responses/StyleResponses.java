package com.familiemunshi.http.dtos.responses;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class StyleResponses {

    private StyleResponses() {
    }

    /** Created fields (IStyleProperty shape) + workflow status + Properties page values. */
    public record StyleResponse(UUID id, String code, String styleType, String sizeChartTemplate, String deliveryMonth,
                                String collectionType, String seasonId, String departmentId, String categoryId,
                                String categoryName, String supplierId, String assignedBranchId,
                                String assignedBranchName, boolean carryOver, boolean autoProtoSr, boolean autoSmsSr,
                                boolean autoFfpSr, List<Map<String, Object>> classification, String copiedFrom,
                                String promoteStatus, Map<String, Object> properties, Instant createdAt,
                                Instant updatedAt) {
    }

    public record SectionResponse(String section, Object data, int version, Instant updatedAt) {
    }

    /** Every saved section of one style; sections never saved are absent. */
    public record WorkspaceResponse(String code, Map<String, SectionResponse> sections) {
    }

    /** One section of one style, for cross-style reads (size charts, POs, ...). */
    public record StyleSectionResponse(String style, String section, Object data, int version) {
    }

    public record SkuLookupResponse(String articleId, Object sku) {
    }

    public record StyleDocumentResponse(String articleId, Object document) {
    }
}
