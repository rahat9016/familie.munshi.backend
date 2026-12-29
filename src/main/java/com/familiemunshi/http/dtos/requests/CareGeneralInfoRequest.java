package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Create (name, purpose required) or partial update (null keeps). */
@Schema(name = "CareGeneralInfoRequest")
public record CareGeneralInfoRequest(
        @Size(min = 1, max = 200) String name,
        @Size(max = 100) String infoType,
        @Pattern(regexp = "Text|Icon") String purpose
) {
}
