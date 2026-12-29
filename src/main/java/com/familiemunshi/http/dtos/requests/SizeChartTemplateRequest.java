package com.familiemunshi.http.dtos.requests;

import com.familiemunshi.jpa.daos.SizeLibraryJson;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Create (name + sizeRangeId required) or partial update (null keeps). */
@Schema(name = "SizeChartTemplateRequest")
public record SizeChartTemplateRequest(
        @Size(min = 1, max = 200) String name,
        @Size(max = 200) String category,
        @Size(max = 200) String fit,
        @Size(max = 50) String division,
        @Size(max = 2000) String image,
        @Size(max = 2000) String additionalImage,
        @Size(max = 4000) String gprDescription,
        @Size(max = 4000) String gprHistory,
        UUID sizeRangeId,
        @Pattern(regexp = "Draft|In Review|Approved") String status,
        @Pattern(regexp = "CM|INCH") String unit,
        @Size(max = 40) Map<@Pattern(regexp = "[A-Za-z]{1,40}") String, @Size(max = 2000) String> info,
        @Size(max = 1000) List<SizeLibraryJson.MeasurementRow> rows
) {
}
