package com.familiemunshi.http.dtos.requests;

import com.familiemunshi.jpa.daos.SizeLibraryJson;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * Create (name required) or partial update (null keeps). `image`: URL/key from
 * /plm-images or "" to clear. `dimensional`: 1–3, 0 clears.
 */
@Schema(name = "SizeRangeRequest")
public record SizeRangeRequest(
        @Size(min = 1, max = 200) String name,
        @Size(max = 2000) String image,
        @Size(max = 50) String defaultSize,
        Boolean grading,
        @Min(0) @Max(3) Integer dimensional,
        @Size(max = 2) Map<@Pattern(regexp = "Size|Length") String, @Size(max = 200) List<@Size(max = 50) String>> selection,
        @Size(max = 2000) List<@Size(max = 120) String> enabledCells,
        @Size(max = 2000) List<@Size(max = 120) String> approvedSizes,
        @Size(max = 200) List<SizeLibraryJson.GradingRow> rows
) {
}
