package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * Create (code optional: the server assigns the next 6-digit number) or
 * partial update (null keeps). `properties`: Properties page values, merged
 * key by key; a key sent as null is removed.
 */
@Schema(name = "StyleRequest")
public record StyleRequest(
        @Pattern(regexp = "^[A-Za-z0-9-]{1,20}$") String code,
        @Size(max = 40) String styleType,
        @Size(max = 200) String sizeChartTemplate,
        @Size(max = 20) String deliveryMonth,
        @Size(max = 60) String collectionType,
        @Size(max = 80) String seasonId,
        @Size(max = 80) String departmentId,
        @Size(max = 80) String categoryId,
        @Size(max = 200) String categoryName,
        @Size(max = 200) String supplierId,
        @Size(max = 80) String assignedBranchId,
        @Size(max = 200) String assignedBranchName,
        Boolean carryOver,
        Boolean autoProtoSr,
        Boolean autoSmsSr,
        Boolean autoFfpSr,
        @Size(max = 10) List<Map<String, Object>> classification,
        @Size(max = 20) String copiedFrom,
        @Pattern(regexp = "Concept|Tech Pack\\(TP\\) Published|Proto Ex|Proto Comment Published|SMS Ex|"
                + "Catalogue Published|Production Tech Pack\\(TP\\) Published|Free For Production|Free For Branch|"
                + "Box Ex|Free For Website|Product Launched") String promoteStatus,
        @Size(max = 200) Map<String, Object> properties
) {
}
