package com.familiemunshi.http.dtos.requests;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

@Getter
@Setter
@Schema(
        name = "AssignRoleDepartmentsRequest",
        description = "Set which departments a role covers. Replaces the previous set."
)
public class AssignRoleDepartmentsRequest {

    @Schema(description = "true = every department, including future ones. departmentIds is ignored.",
            requiredMode = REQUIRED, example = "false")
    @NotNull(message = "allDepartments is required")
    private Boolean allDepartments;

    @Schema(description = "Departments this role covers. Required when allDepartments is false.",
            requiredMode = NOT_REQUIRED)
    private List<UUID> departmentIds;

    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "departmentIds is required when allDepartments is false")
    public boolean isDepartmentIdsValid() {
        return !Boolean.FALSE.equals(allDepartments)
                || (departmentIds != null && !departmentIds.isEmpty());
    }
}
