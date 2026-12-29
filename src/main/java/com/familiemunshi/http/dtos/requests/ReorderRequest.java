package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Schema(name = "ReorderRequest", description = "Every row id exactly once, in the new display order.")
public class ReorderRequest {

    @NotNull(message = "ids is required")
    private List<@NotNull UUID> ids;
}
