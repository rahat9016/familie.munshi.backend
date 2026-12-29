package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * Create (material + materialType required) or partial update (null keeps).
 * `details`: the detail page's other text/flag fields, merged key by key.
 * `images`: gallery as URLs/keys from /plm-images, first = thumbnail.
 * `coloredMaterials` / `materialSizes`: replaced whole.
 */
@Schema(name = "MaterialRequest")
public record MaterialRequest(
        @Size(min = 1, max = 300) String material,
        @Size(min = 1, max = 50) String materialType,
        @Size(max = 200) String materialClass,
        @Size(max = 200) String materialSubClass,
        @Pattern(regexp = "Approved|Draft|Banned") String approvalState,
        Boolean isActive,
        Boolean isSustainable,
        @Pattern(regexp = "^[A-Z0-9]{1,8}-[A-Z0-9]{1,8}$") String codePrefix,
        @Size(max = 30) List<@Size(max = 2000) String> images,
        @Size(max = 200) List<Map<String, Object>> coloredMaterials,
        @Size(max = 200) List<Map<String, Object>> materialSizes,
        @Size(max = 150) Map<String, Object> details
) {
}
