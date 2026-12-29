package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Schema(name = "MaterialSubClassRequest")
public record MaterialSubClassRequest(UUID classId, @Size(min = 1, max = 200) String name) {
}
