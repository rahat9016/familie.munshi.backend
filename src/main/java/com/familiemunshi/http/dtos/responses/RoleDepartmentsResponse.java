package com.familiemunshi.http.dtos.responses;

import com.familiemunshi.service.entities.RoleDepartments;

import java.util.List;
import java.util.UUID;

public record RoleDepartmentsResponse(
        UUID roleId,
        boolean allDepartments,
        List<Item> departments
) {
    public record Item(UUID id, String name) {}

    public static RoleDepartmentsResponse from(RoleDepartments rd) {
        return new RoleDepartmentsResponse(
                rd.roleId(),
                rd.allDepartments(),
                rd.departments().stream().map(d -> new Item(d.id(), d.name())).toList()
        );
    }
}
