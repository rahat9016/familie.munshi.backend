package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/** Create (name, careType, purpose required) or partial update (null keeps). */
@Schema(name = "CareLabelRequest")
public record CareLabelRequest(
        @Size(min = 1, max = 200) String name,
        @Pattern(regexp = "Wash|Bleach|Dry|Iron|Dry Clean|Wash Text|Dry Text|Iron Text|Dry Clean Text|Special Care Label")
        String careType,
        @Pattern(regexp = "Text|Icon") String purpose,
        @Size(max = 50) String symbol,
        @Size(max = 2000) String german,
        @Size(max = 2000) String english,
        @Size(max = 60) List<@Size(min = 1, max = 60) String> languages,
        @Size(max = 60) Map<@Size(min = 1, max = 60) String, @Size(max = 2000) String> translations,
        @Size(max = 2000) String image,
        Boolean active
) {
}
