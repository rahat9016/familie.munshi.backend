package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(name = "CareLanguageRequest")
public record CareLanguageRequest(@NotBlank @Size(max = 60) String name) {
}
