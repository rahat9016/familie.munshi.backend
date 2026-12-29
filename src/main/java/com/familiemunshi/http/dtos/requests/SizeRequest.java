package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** Create (name + dimensionType required) or partial update (null keeps). */
@Schema(name = "SizeRequest")
public record SizeRequest(
        @Size(min = 1, max = 50) String name,
        @Pattern(regexp = "Size|Length", message = "dimensionType must be Size or Length") String dimensionType,
        @Size(max = 6) Map<@Pattern(regexp = "D|US|UK|F|AUS|ASIAN") String, @Size(max = 50) String> sizeTypes,
        Boolean priceTag
) {
}
