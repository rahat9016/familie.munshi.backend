package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Whole section document plus the version it was based on (0 for a new section). */
@Schema(name = "StyleSectionRequest")
public record StyleSectionRequest(@NotNull Object data, @NotNull @Min(0) Integer version) {
}
