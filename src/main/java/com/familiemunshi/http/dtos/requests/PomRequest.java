package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** Create (code required) or partial update (null keeps). `image`: URL/key or "" to clear. */
@Schema(name = "PomRequest")
public record PomRequest(
        @Size(min = 1, max = 50) String code,
        @Size(max = 1000) String description,
        @Size(max = 2000) String image,
        Boolean active
) {
}
