package com.familiemunshi.service.entities;

import com.familiemunshi.service.enums.PermissionCode;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record DepartmentAccess(
        Set<String> everywhere,
        Map<UUID, Set<String>> perDepartment
) {
    public boolean has(UUID departmentId, PermissionCode permission) {
        String code = permission.name();
        return everywhere.contains(code)
                || perDepartment.getOrDefault(departmentId, Set.of()).contains(code);
    }

    public boolean hasEverywhere(PermissionCode permission) {
        return everywhere.contains(permission.name());
    }

    public boolean covers(UUID departmentId) {
        return coversAllDepartments() || perDepartment.containsKey(departmentId);
    }

    public boolean coversAllDepartments() {
        return !everywhere.isEmpty();
    }

    public Set<UUID> departmentsWith(PermissionCode permission) {
        String code = permission.name();
        return perDepartment.entrySet().stream()
                .filter(e -> e.getValue().contains(code))
                .map(Map.Entry::getKey)
                .collect(Collectors.toUnmodifiableSet());
    }
}
