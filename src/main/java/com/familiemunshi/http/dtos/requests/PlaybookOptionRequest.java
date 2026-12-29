package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Create (name, type, applicationArea required) or partial update (null keeps). `images`: URLs/keys from /plm-images. */
@Schema(name = "PlaybookOptionRequest")
public record PlaybookOptionRequest(
        @Size(min = 1, max = 200) String name,
        @Size(min = 1, max = 100) String type,
        @Pattern(regexp = "Style|Material|Color Way|Size Chart Template|Care Label Info|Supplier|General")
        String applicationArea,
        @Size(max = 2000) String description,
        @Size(max = 20) List<@Size(max = 2000) String> images
) {
}
