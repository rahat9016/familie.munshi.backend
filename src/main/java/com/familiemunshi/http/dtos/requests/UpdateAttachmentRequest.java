package com.familiemunshi.http.dtos.requests;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(name = "UpdateAttachmentRequest", description = "Rename and/or describe an attachment; null keeps the value.")
public class UpdateAttachmentRequest {

    @Size(min = 1, max = 255)
    @Pattern(regexp = "^[^/\\\\\\u0000-\\u001F]+$", message = "File name contains invalid characters")
    private String name;

    @Size(max = 2000)
    private String description;
}
