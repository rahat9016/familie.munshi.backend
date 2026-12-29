package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(name = "MaterialClassRequest")
public record MaterialClassRequest(@Size(min = 1, max = 50) String materialType, @Size(min = 1, max = 200) String name) {
}
