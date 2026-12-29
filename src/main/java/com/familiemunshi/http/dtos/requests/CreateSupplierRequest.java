package com.familiemunshi.http.dtos.requests;

import com.familiemunshi.service.entities.Supplier;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Getter
@Setter
@Schema(name = "CreateSupplierRequest",
        description = "New factory. Supplier ID (code) is generated; state starts PENDING; other fields are edited later.")
public class CreateSupplierRequest {

    @Schema(description = "Factory name, unique (case-insensitive)", requiredMode = REQUIRED, maxLength = 200,
            example = "Hangzhou HS Fashion Corporation Ltd.")
    @NotBlank(message = "Name is required")
    @Size(max = 200, message = "Name cannot exceed 200 characters")
    private String name;

    @Schema(description = "Contact email", requiredMode = NOT_REQUIRED, example = "sales@hsfashion.cn")
    @Email(message = "Email must be valid")
    @Size(max = 255, message = "Email cannot exceed 255 characters")
    private String email;

    public Supplier toEntity() {
        return Supplier.newDraft(name, email);
    }
}
